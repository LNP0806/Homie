package com.homie.app.feature.matching.autopilot

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.io.IOException
import org.junit.Test

class GeminiRestAutopilotPlannerTest {

    private fun reply(vararg parts: String) =
        """{"candidates":[{"content":{"parts":[${parts.joinToString(",")}]}}]}"""

    private fun call(name: String, args: String) = """{"functionCall":{"name":"$name","args":$args}}"""

    @Test
    fun bodyDeclaresTheFunctionsWithScreenEnumAndNoKey() {
        val body = GeminiRestAutopilotPlanner.requestBody("mở lịch hẹn")
        val json = JSONObject(body)
        val declarations = json.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations")
        assertEquals(listOf("navigate", "answer", "explorer_action", "scroll", "go_back", "set_setting", "search_rooms", "matching_action", "select_tab", "save_listing", "create_listing", "edit_listing", "edit_profile", "coliving_action", "squad_action", "admin_action", "cannot_do"), (0 until declarations.length()).map { declarations.getJSONObject(it).getString("name") })
        val enum = declarations.getJSONObject(0).getJSONObject("parameters").getJSONObject("properties")
            .getJSONObject("screen").getJSONArray("enum")
        assertEquals(21, enum.length())
        val explorer = declarations.getJSONObject(2).getJSONObject("parameters")
        assertEquals("INTEGER", explorer.getJSONObject("properties").getJSONObject("count").getString("type"))
        assertEquals(listOf("action"), (0 until explorer.getJSONArray("required").length()).map { explorer.getJSONArray("required").getString(it) })
        assertFalse(declarations.getJSONObject(4).has("parameters"))
        assertEquals("mở lịch hẹn", json.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text"))
        assertFalse(body.contains("AIza"))
    }

    @Test
    fun parsesCallsInOrder() {
        val result = GeminiRestAutopilotPlanner.parse(
            reply(call("navigate", """{"screen":"ai_assistant"}"""), call("navigate", """{"screen":"match_explorer"}"""))
        ) as PlanResult.Planned
        assertEquals(listOf("ai_assistant", "match_explorer"), result.steps.map { (it as AutopilotAction.Navigate).screenId })
    }

    @Test
    fun parsesTextOnlyAsAnswer() {
        assertEquals(
            PlanResult.Planned(listOf(AutopilotAction.Answer("Chào bạn"))),
            GeminiRestAutopilotPlanner.parse(reply("""{"text":"Chào bạn"}"""))
        )
    }

    @Test
    fun callWinsOverMixedText() {
        val result = GeminiRestAutopilotPlanner.parse(
            reply("""{"text":"Đang mở"}""", call("navigate", """{"screen":"map"}"""))
        ) as PlanResult.Planned
        assertEquals(1, result.steps.size)
        assertTrue(result.steps[0] is AutopilotAction.Navigate)
    }

    @Test
    fun emptyCandidatesIsNotUnderstood() {
        assertEquals(PlanResult.NotUnderstood, GeminiRestAutopilotPlanner.parse("""{"candidates":[]}"""))
        assertEquals(PlanResult.NotUnderstood, GeminiRestAutopilotPlanner.parse("{}"))
    }

    @Test
    fun malformedJsonIsFailedAndDoesNotThrow() {
        assertEquals(PlanResult.Failed, GeminiRestAutopilotPlanner.parse("not json"))
        assertEquals(PlanResult.Failed, GeminiRestAutopilotPlanner.parse(""))
    }

    @Test
    fun stalledCallReturnsFailedWithinTheBoundAndIsAborted() {
        val release = CountDownLatch(1)
        var aborted = false
        val stalled = object : GeminiRestAutopilotPlanner.BlockingCall {
            override fun execute(body: String): String {
                release.await()
                throw IOException("aborted")
            }

            override fun abort() {
                aborted = true
                release.countDown()
            }
        }
        val planner = GeminiRestAutopilotPlanner(300, 10) { stalled }
        val started = System.nanoTime()
        val result = runBlocking { planner.plan("mở lịch hẹn") }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertEquals(PlanResult.Failed, result)
        assertTrue("took $elapsedMs ms", elapsedMs < 3_000)
        assertTrue(aborted)
    }

    private class ScriptedCall(private val script: MutableList<() -> String>, val requests: MutableList<String>) :
        GeminiRestAutopilotPlanner.BlockingCall {
        override fun execute(body: String): String {
            requests += body
            return script.removeAt(0)()
        }

        override fun abort() = Unit
    }

    private fun scripted(vararg steps: () -> String): Pair<GeminiRestAutopilotPlanner, MutableList<String>> {
        val script = steps.toMutableList()
        val requests = mutableListOf<String>()
        return GeminiRestAutopilotPlanner(2_000, 10) { ScriptedCall(script, requests) } to requests
    }

    @Test
    fun overloadThenSuccessRetriesOnce() {
        val ok = reply(call("navigate", """{"screen":"map"}"""))
        val (planner, requests) = scripted({ throw IOException("Gemini HTTP 503") }, { ok })
        val result = runBlocking { planner.plan("mở bản đồ") } as PlanResult.Planned
        assertEquals(2, requests.size)
        assertTrue(result.steps.single() is AutopilotAction.Navigate)
    }

    @Test
    fun overloadTwiceFailsAfterOneRetry() {
        val (planner, requests) = scripted({ throw IOException("Gemini HTTP 503") }, { throw IOException("Gemini HTTP 503") })
        assertEquals(PlanResult.Failed, runBlocking { planner.plan("x") })
        assertEquals(2, requests.size)
    }

    @Test
    fun quotaIsReportedWithoutRetry() {
        val (planner, requests) = scripted({ throw IOException("Gemini HTTP 429") })
        assertEquals(PlanResult.Quota, runBlocking { planner.plan("x") })
        assertEquals(1, requests.size)
    }

    @Test
    fun otherHttpErrorFailsWithoutRetry() {
        val (planner, requests) = scripted({ throw IOException("Gemini HTTP 500") })
        assertEquals(PlanResult.Failed, runBlocking { planner.plan("x") })
        assertEquals(1, requests.size)
    }

    @Test
    fun firebaseStatusNamesClassifyLikeHttpCodes() {
        assertEquals(AiFailure.QUOTA, classifyAiFailure(RuntimeException("RESOURCE_EXHAUSTED: quota")))
        assertEquals(AiFailure.TRANSIENT, classifyAiFailure(RuntimeException("UNAVAILABLE")))
        assertEquals(AiFailure.OTHER, classifyAiFailure(RuntimeException("port 15429 refused")))
    }

    @Test
    fun modelIsTheAutopilotModel() {
        assertEquals("gemini-3.5-flash-lite", AUTOPILOT_MODEL)
    }
}
