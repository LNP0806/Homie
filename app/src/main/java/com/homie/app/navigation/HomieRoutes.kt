package com.homie.app.navigation

/**
 * All 28 screen routes mapped 1-to-1 with Proposal-Mobile.md.
 */
object HomieRoutes {
    // Module 1: Identity & Trust (23120292 - Nguyễn Quốc Lộc)
    const val ONBOARDING_AUTH = "identity/onboarding_auth"
    const val LIFESTYLE_QUIZ = "identity/lifestyle_quiz"
    const val MY_PROFILE = "identity/my_profile"
    const val KYC_VERIFICATION = "identity/kyc"
    const val USER_COMPATIBILITY = "identity/user_profile/{userId}"
    const val NOTIFICATIONS = "identity/notifications"
    const val SETTINGS_PRIVACY = "identity/settings"

    fun userCompatibility(userId: String = "demo_user") = "identity/user_profile/$userId"

    // Module 2: Listings & Discovery (23120321 - Lâm Nhật Phong)
    const val HOME_FEED = "listings/home_feed"
    const val CREATE_EDIT_LISTING = "listings/create_edit"
    const val LISTING_DETAIL = "listings/detail/{listingId}"
    const val SEARCH_FILTER = "listings/search_filter"
    const val MAP_VIEW = "listings/map_view"
    const val MY_AND_SAVED_LISTINGS = "listings/my_saved"
    const val REPORT_AND_HISTORY = "listings/report_history"

    fun listingDetail(listingId: String = "demo_listing") = "listings/detail/$listingId"

    // Module 3: Matching & Communication (23120322 - Lê Thanh Phong)
    const val MATCH_EXPLORER = "matching/explorer"
    const val MATCHES_AND_REQUESTS = "matching/matches_requests"
    const val CHAT = "matching/chat/{conversationId}"
    const val APPOINTMENTS = "matching/appointments"
    const val SQUAD = "matching/squad"
    const val REVIEWS = "matching/reviews"
    const val AI_ASSISTANT = "matching/ai_assistant"

    /** The running or just-ended 1-1 call; the content comes from `CallManager`, so it has no arguments. */
    const val CALL = "matching/call"

    /** Opens the 1-1 chat with [CHAT_WITH]'s user; the conversation is created on first open. */
    const val CHAT_WITH = "matching/chat/with/{userId}"

    fun chat(conversationId: String) = "matching/chat/$conversationId"

    fun chatWith(userId: String) = "matching/chat/with/$userId"

    // Module 4: Co-living & Admin (24120463 - Nguyễn Hồ Quang Tiến)
    const val AGREEMENT = "coliving/agreement"
    const val SPLIT_EXPENSES = "coliving/expenses"
    const val CHORES = "coliving/chores"
    const val HOUSEHOLD_BOARD = "coliving/household_board"
    const val ADMIN_DASHBOARD = "admin/dashboard"
    const val ADMIN_MODERATION = "admin/moderation"
    const val ADMIN_MANAGEMENT = "admin/management"

    val topLevelTabs = setOf(
        HOME_FEED,
        MATCH_EXPLORER,
        MATCHES_AND_REQUESTS,
        HOUSEHOLD_BOARD,
        MY_PROFILE
    )
}
