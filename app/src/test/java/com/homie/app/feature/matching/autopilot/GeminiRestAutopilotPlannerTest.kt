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
    fun bodyDeclaresBothFunctionsWithScreenEnumAndNoKey() {
        val body = GeminiRestAutopilotPlanner.requestBody("mở lịch hẹn")
        val json = JSONObject(body)
        val declarations = json.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations")
        assertEquals(listOf("navigate", "answer"), (0 until declarations.length()).map { declarations.getJSONObject(it).getString("name") })
        val enum = declarations.getJSONObject(0).getJSONObject("parameters").getJSONObject("properties")
            .getJSONObject("screen").getJSONArray("enum")
        assertEquals(21, enum.length())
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
        val planner = GeminiRestAutopilotPlanner(300) { stalled }
        val started = System.nanoTime()
        val result = runBlocking { planner.plan("mở lịch hẹn") }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertEquals(PlanResult.Failed, result)
        assertTrue("took $elapsedMs ms", elapsedMs < 3_000)
        assertTrue(aborted)
    }
}
