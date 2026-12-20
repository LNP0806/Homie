package com.homie.app.feature.matching.autopilot

import com.homie.app.navigation.HomieRoutes

/** A switch on the Settings screen that autopilot may set; [kind] tells which values it takes. */
enum class SettingKey(val id: String, val label: String, val language: Boolean = false) {
    DARK_MODE("dark_mode", "chế độ tối"),
    LANGUAGE("language", "ngôn ngữ", language = true),
    NOTIF_MATCH("notif_match", "thông báo ghép đôi"),
    NOTIF_CHAT("notif_chat", "thông báo tin nhắn mới"),
    NOTIF_APPOINTMENT("notif_appointment", "thông báo lịch hẹn xem phòng"),
    NOTIF_HOUSEHOLD("notif_household", "thông báo cập nhật phòng chung"),
    PROFILE_VISIBLE("profile_visible", "hiển thị hồ sơ trong tìm kiếm");

    companion object {
        fun byId(id: String?): SettingKey? = entries.firstOrNull { it.id == id?.trim() }
    }
}

/** Filters of a room search, already resolved to the screen's catalog values (see [SearchFilterMapper]). */
data class SearchSpec(
    val districts: List<String> = emptyList(),
    val minPriceVnd: Long? = null,
    val maxPriceVnd: Long? = null,
    val roomTypes: List<String> = emptyList(),
    val amenities: List<String> = emptyList(),
    val keyword: String? = null,
    val sortBy: String? = null,
    /** District words the catalog does not know; reported to the user instead of silently dropped. */
    val unknownDistricts: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = districts.isEmpty() && minPriceVnd == null && maxPriceVnd == null && roomTypes.isEmpty() &&
            amenities.isEmpty() && keyword == null && sortBy == null && unknownDistricts.isEmpty()
}

/** A command a visible screen carries out through its own view model, after autopilot opened it at [route]. */
sealed interface ScreenCommand {
    val route: String

    /** [value] is "on"/"off" for a switch and "vi"/"en" for the language. */
    data class SetSetting(val key: SettingKey, val value: String) : ScreenCommand {
        override val route: String get() = HomieRoutes.SETTINGS_PRIVACY
    }

    data class SearchRooms(val spec: SearchSpec) : ScreenCommand {
        override val route: String get() = HomieRoutes.SEARCH_FILTER
    }

    /** Selects [tab] on its tabbed screen; the screen reads the selected tab back before the step is reported. */
    data class SelectTab(val tab: AutopilotTab) : ScreenCommand {
        override val route: String get() = TabCatalog.route(tab).orEmpty()
    }

    /** Saves ([save] true) or unsaves the listing whose detail screen is open. */
    data class SaveListing(val save: Boolean) : ScreenCommand {
        override val route: String get() = HomieRoutes.LISTING_DETAIL
    }
}

sealed interface ScreenOutcome {
    /** [text] says what was done; [undo] puts the previous state back, null when there is nothing to undo. */
    data class Done(val text: String, val undo: (() -> Unit)? = null) : ScreenOutcome
    data class Failed(val message: String) : ScreenOutcome
}

/** What a screen offers to the autopilot while it is composed. */
interface ScreenHandler {
    fun isReady(): Boolean
    suspend fun handle(command: ScreenCommand): ScreenOutcome
}
