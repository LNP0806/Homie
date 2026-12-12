package com.homie.app.core.data.fake

import com.homie.app.core.model.LifestyleProfile
import com.homie.app.core.model.User

/** Id of the signed-in user when Firebase is not configured. */
const val DEMO_USER_ID = "demo_me"

/** Demo users and lifestyle profiles shared by every module while data is faked. */
object FakeDataset {

    val users: List<User> = listOf(
        demoUser(DEMO_USER_ID, "Bạn (Demo)", "female", 2003, "ĐH Khoa học Tự nhiên", listOf("Đọc sách", "Nấu ăn")),
        demoUser("demo_linh", "Ngọc Linh", "female", 2003, "ĐH Khoa học Tự nhiên", listOf("Nấu ăn", "Yoga")),
        demoUser("demo_minh", "Quang Minh", "male", 2002, "ĐH Bách khoa", listOf("Chơi game", "Bóng đá")),
        demoUser("demo_trang", "Thu Trang", "female", 2004, "ĐH Kinh tế", listOf("Âm nhạc", "Du lịch")),
        demoUser("demo_huy", "Gia Huy", "male", 2001, "Công ty phần mềm", listOf("Chạy bộ", "Cà phê")),
        demoUser("demo_an", "Bình An", "other", 2003, "ĐH Sư phạm", listOf("Vẽ", "Phim")),
        demoUser("demo_vy", "Khánh Vy", "female", 2002, "ĐH Ngoại thương", listOf("Nhảy", "Mèo")),
        demoUser("demo_duc", "Anh Đức", "male", 2000, "Công ty thiết kế", listOf("Nhiếp ảnh", "Gym"))
    )

    val lifestyleProfiles: List<LifestyleProfile> = listOf(
        profile(DEMO_USER_ID, sleep = 0.3, clean = 0.8, smoke = 0.0, pet = 0.6, cook = 0.7, guest = 0.3, noise = 0.3),
        profile("demo_linh", sleep = 0.25, clean = 0.85, smoke = 0.0, pet = 0.7, cook = 0.8, guest = 0.3, noise = 0.25),
        profile("demo_minh", sleep = 0.9, clean = 0.4, smoke = 0.3, pet = 0.3, cook = 0.3, guest = 0.7, noise = 0.8),
        profile("demo_trang", sleep = 0.5, clean = 0.7, smoke = 0.0, pet = 0.5, cook = 0.5, guest = 0.4, noise = 0.4),
        profile("demo_huy", sleep = 0.2, clean = 0.9, smoke = 0.0, pet = 0.2, cook = 0.6, guest = 0.2, noise = 0.2),
        profile("demo_an", sleep = 0.7, clean = 0.6, smoke = 0.1, pet = 0.9, cook = 0.4, guest = 0.5, noise = 0.5),
        profile("demo_vy", sleep = 0.4, clean = 0.75, smoke = 0.0, pet = 0.95, cook = 0.6, guest = 0.35, noise = 0.3),
        profile("demo_duc", sleep = 0.8, clean = 0.5, smoke = 0.6, pet = 0.4, cook = 0.2, guest = 0.6, noise = 0.7)
    )

    fun userById(uid: String): User? = users.firstOrNull { it.uid == uid }

    fun profileById(uid: String): LifestyleProfile? = lifestyleProfiles.firstOrNull { it.uid == uid }

    private fun demoUser(
        uid: String,
        name: String,
        gender: String,
        birthYear: Int,
        school: String,
        hobbies: List<String>
    ) = User(
        uid = uid,
        email = "$uid@homie.demo",
        displayName = name,
        gender = gender,
        birthYear = birthYear,
        bio = "Tìm bạn ở ghép sạch sẽ, tôn trọng không gian chung.",
        schoolOrCompany = school,
        hobbies = hobbies
    )

    private fun profile(
        uid: String,
        sleep: Double,
        clean: Double,
        smoke: Double,
        pet: Double,
        cook: Double,
        guest: Double,
        noise: Double
    ) = LifestyleProfile(
        uid = uid,
        sleepSchedule = sleep,
        cleanliness = clean,
        smokingTolerance = smoke,
        petTolerance = pet,
        cookingFrequency = cook,
        guestFrequency = guest,
        noiseTolerance = noise,
        preferredDistricts = listOf("Quận 1", "Quận 5", "Thủ Đức")
    )
}
