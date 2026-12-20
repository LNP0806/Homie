package com.homie.app.feature.matching.autopilot

/**
 * Checks the model's choice against the words the user typed, so a wrong guess (a screen or tab nobody asked for) is
 * never reported as done. Matching is by whole words, without case or diacritics.
 */
object RequestCheck {

    /** Words a user may say for each catalog screen, besides its label. */
    private val screenAliases = mapOf(
        "home_feed" to listOf("trang chu", "home", "feed", "tin dang"),
        "lifestyle_quiz" to listOf("trac nghiem", "quiz", "loi song"),
        "my_profile" to listOf("ho so", "profile", "trang ca nhan", "cua toi"),
        "kyc" to listOf("xac minh", "kyc", "danh tinh"),
        "notifications" to listOf("thong bao", "notification"),
        "settings" to listOf("cai dat", "setting", "quyen rieng tu"),
        "create_listing" to listOf("dang tin", "tao tin", "dang phong", "dang bai"),
        "search" to listOf("tim kiem", "tim phong", "bo loc", "search", "loc"),
        "map" to listOf("ban do", "map"),
        "my_listings" to listOf("tin cua toi", "tin da luu", "da luu", "tin dang", "luu"),
        "reports" to listOf("bao cao", "lich su"),
        "match_explorer" to listOf("ghep doi", "explorer", "luot"),
        "matches" to listOf("nhan tin", "tin nhan", "da ghep", "loi moi", "matches", "chat"),
        "appointments" to listOf("lich hen", "hen", "appointment"),
        "squad" to listOf("nhom thue chung", "nhom", "squad", "thue chung"),
        "reviews" to listOf("danh gia", "review"),
        "ai_assistant" to listOf("tro ly", "ai", "assistant", "tro chuyen"),
        "agreement" to listOf("thoa thuan", "hop dong", "agreement", "o ghep"),
        "split_expenses" to listOf("chia chi phi", "chi phi", "khoan chi", "chia tien", "expense", "cong no", "chi tieu"),
        "chores" to listOf("viec nha", "chores", "truc nhat"),
        "household_board" to listOf("phong chung", "bang tin", "household", "thanh vien", "mua sam")
    )

    /** True when [text] holds [phrase] as whole words. */
    private fun mentions(text: String, phrase: String): Boolean = " ${words(text)} ".contains(" ${words(phrase)} ")

    /** Folded text with every run of punctuation or spaces reduced to one space ("lịch hẹn, bản đồ" -> "lich hen ban do"). */
    private fun words(text: String): String = text.foldVi().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private fun mentionsAny(text: String, phrases: List<String>): Boolean = phrases.any { mentions(text, it) }

    /** [asked] is what the user said for the screen (or the whole command): it must name the screen's label or an alias. */
    fun screenAsked(screen: AutopilotScreen, asked: String): Boolean =
        mentionsAny(asked, listOf(screen.label, screen.id.replace('_', ' ')) + screenAliases[screen.id].orEmpty())

    fun tabAsked(tab: AutopilotTab, command: String): Boolean =
        mentionsAny(command, listOf(tab.label) + tab.aliases)
}
