package com.homie.app.feature.listings.data.fake

import com.homie.app.core.data.fake.DEMO_USER_ID
import com.homie.app.core.model.Listing
import com.homie.app.core.model.ListingStatus
import com.homie.app.core.model.ListingType
import com.homie.app.core.model.Report
import com.homie.app.feature.listings.model.ListingFilterCriteria
import com.homie.app.feature.listings.model.ListingSortBy
import com.homie.app.feature.listings.model.SavedFilter
import com.homie.app.feature.listings.model.SavedListing
import com.homie.app.feature.listings.model.ViewHistoryEntry

/**
 * Rich HCMC seed data for Module 2, linked to FakeDataset users.
 */
object FakeListingsSeed {

    private const val BASE_TIME = 1_765_000_000_000L

    val listings: List<Listing> = listOf(
        Listing(
            id = "demo_listing",
            ownerId = "demo_linh",
            type = ListingType.HAS_ROOM,
            title = "Phòng trọ ban công thoáng gần ĐH KHTN Quận 5",
            description = "Phòng 25m2 sạch sẽ, giờ giấc tự do, đã có máy lạnh và tủ lạnh. Mình ở 1 người muốn tìm thêm 1 bạn nữ ngăn nắp, ít nấu đồ nặng mùi.",
            pricePerMonthVnd = 3_400_000L,
            depositVnd = 3_400_000L,
            areaSqm = 25.0,
            roomType = "phong_tro",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Máy giặt", "Chỗ để xe", "Giờ giấc tự do", "Ban công"),
            imageUrls = listOf(
                "https://images.unsplash.com/photo-1522708323590-d24dbb6b0267?w=800",
                "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?w=800",
                "https://images.unsplash.com/photo-1484154218962-a197022b5858?w=800"
            ),
            address = "227 Nguyễn Văn Cừ, Phường 4",
            district = "Quận 5",
            latitude = 10.761840,
            longitude = 106.681950,
            preferredGender = "female",
            minAge = 19,
            maxAge = 26,
            status = ListingStatus.ACTIVE,
            viewCount = 128,
            saveCount = 19,
            createdAt = BASE_TIME - 3600_000L * 4,
            updatedAt = BASE_TIME - 3600_000L * 2
        ),
        Listing(
            id = "listing_2",
            ownerId = "demo_huy",
            type = ListingType.HAS_ROOM,
            title = "Căn hộ mini 2PN chung cư Phạm Viết Chánh, Bình Thạnh",
            description = "Cần tìm 1 bạn ở ghép phòng ngủ riêng, chung bếp và phòng khách. Khu vực yên tĩnh, gần cầu Thị Nghè tiện sang Q1.",
            pricePerMonthVnd = 5_200_000L,
            depositVnd = 5_200_000L,
            areaSqm = 45.0,
            roomType = "chung_cu_mini",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Máy giặt", "Bếp riêng", "Tủ lạnh", "Bảo vệ 24/7"),
            imageUrls = listOf(
                "https://images.unsplash.com/photo-1560448204-e02f11c3d0e2?w=800",
                "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688?w=800"
            ),
            address = "78 Phạm Viết Chánh, Phường 19",
            district = "Bình Thạnh",
            latitude = 10.791850,
            longitude = 106.706920,
            preferredGender = "male",
            minAge = 21,
            maxAge = 29,
            status = ListingStatus.ACTIVE,
            viewCount = 94,
            saveCount = 14,
            createdAt = BASE_TIME - 3600_000L * 10,
            updatedAt = BASE_TIME - 3600_000L * 5
        ),
        Listing(
            id = "listing_3",
            ownerId = "demo_trang",
            type = ListingType.HAS_ROOM,
            title = "Phòng full nội thất Võ Văn Tần Quận 3, đi bộ sang UEH",
            description = "Phòng rộng 28m2 có gác, cửa sổ lớn, hẻm xe hơi an ninh. Tìm bạn nữ văn phòng hoặc sinh viên năm 3-4.",
            pricePerMonthVnd = 4_100_000L,
            depositVnd = 4_100_000L,
            areaSqm = 28.0,
            roomType = "phong_tro",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Chỗ để xe", "Giờ giấc tự do", "Bảo vệ 24/7"),
            imageUrls = listOf(
                "https://images.unsplash.com/photo-1493809842364-78817add7ffb?w=800",
                "https://images.unsplash.com/photo-1513694203232-719a280e022f?w=800"
            ),
            address = "180 Võ Văn Tần, Phường 5",
            district = "Quận 3",
            latitude = 10.775120,
            longitude = 106.688740,
            preferredGender = "female",
            minAge = 20,
            maxAge = 27,
            status = ListingStatus.ACTIVE,
            viewCount = 81,
            saveCount = 12,
            createdAt = BASE_TIME - 3600_000L * 16,
            updatedAt = BASE_TIME - 3600_000L * 8
        ),
        Listing(
            id = "listing_4",
            ownerId = "demo_vy",
            type = ListingType.HAS_ROOM,
            title = "Chung cư D2 Bình Thạnh cho nuôi mèo, gần ĐH Ngoại thương",
            description = "Nhà có sẵn 1 bé mèo ngoan, phòng sạch sẽ, thích nấu ăn cuối tuần. Ưu tiên bạn yêu động vật và không hút thuốc.",
            pricePerMonthVnd = 3_800_000L,
            depositVnd = 3_800_000L,
            areaSqm = 32.0,
            roomType = "chung_cu_mini",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Máy giặt", "Bếp riêng", "Cho nuôi thú cưng", "Ban công"),
            imageUrls = listOf(
                "https://images.unsplash.com/photo-1536376072261-38c75010e6c9?w=800"
            ),
            address = "45 Nguyễn Gia Trí (D2), Phường 25",
            district = "Bình Thạnh",
            latitude = 10.804920,
            longitude = 106.715430,
            preferredGender = "female",
            minAge = 19,
            maxAge = 27,
            status = ListingStatus.ACTIVE,
            viewCount = 112,
            saveCount = 24,
            createdAt = BASE_TIME - 3600_000L * 20,
            updatedAt = BASE_TIME - 3600_000L * 6
        ),
        Listing(
            id = "listing_5",
            ownerId = "demo_minh",
            type = ListingType.HAS_ROOM,
            title = "Phòng trọ sinh viên gần ĐH Bách khoa Quận 10",
            description = "Gần cổng Lý Thường Kiệt, có chỗ để xe miễn phí, máy giặt chung. Ở tối đa 3 người, giờ giấc thoải mái.",
            pricePerMonthVnd = 2_400_000L,
            depositVnd = 2_000_000L,
            areaSqm = 22.0,
            roomType = "phong_tro",
            currentOccupants = 2,
            maxOccupants = 3,
            amenities = listOf("Wifi", "Chỗ để xe", "Máy giặt", "Giờ giấc tự do"),
            imageUrls = listOf(
                "https://images.unsplash.com/photo-1554995207-c18c203602cb?w=800"
            ),
            address = "268 Lý Thường Kiệt, Phường 14",
            district = "Quận 10",
            latitude = 10.772650,
            longitude = 106.659120,
            preferredGender = "male",
            minAge = 18,
            maxAge = 26,
            status = ListingStatus.ACTIVE,
            viewCount = 67,
            saveCount = 7,
            createdAt = BASE_TIME - 3600_000L * 28,
            updatedAt = BASE_TIME - 3600_000L * 12
        ),
        Listing(
            id = "listing_6",
            ownerId = "demo_duc",
            type = ListingType.HAS_ROOM,
            title = "Căn hộ cao cấp Quận 1 giá siêu rẻ - chuyển cọc trước giữ chỗ",
            description = "Căn hộ 60m2 ngay Nguyễn Huệ full đồ chỉ 1.2 triệu/tháng, cần chuyển cọc trước mới xem phòng vì chủ đi công tác.",
            pricePerMonthVnd = 1_200_000L,
            depositVnd = 3_000_000L,
            areaSqm = 60.0,
            roomType = "can_ho",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Bảo vệ 24/7"),
            imageUrls = listOf(
                "https://images.unsplash.com/photo-1522708323590-d24dbb6b0267?w=800"
            ),
            address = "120 Nguyễn Huệ, Bến Nghé",
            district = "Quận 1",
            latitude = 10.774510,
            longitude = 106.703410,
            preferredGender = "any",
            minAge = 18,
            maxAge = 35,
            status = ListingStatus.ACTIVE,
            viewCount = 45,
            saveCount = 2,
            aiScamFlagged = true,
            aiScamReason = "Giá thuê 1.2tr thấp bất thường tại Quận 1; nhắc chuyển cọc trước khi xem phòng; ảnh trùng lặp",
            createdAt = BASE_TIME - 3600_000L * 32,
            updatedAt = BASE_TIME - 3600_000L * 14
        ),
        Listing(
            id = "listing_7",
            ownerId = "demo_an",
            type = ListingType.SEEKING_ROOM,
            title = "Tìm phòng hoặc bạn cùng thuê khu Làng ĐH Thủ Đức",
            description = "Mình là sinh viên năm 3, ngân sách tầm 2-2.8tr/người. Cần tìm phòng thoáng hoặc ghép nhóm 2-3 bạn thuê chung cư mini.",
            pricePerMonthVnd = 2_600_000L,
            depositVnd = 2_600_000L,
            areaSqm = 25.0,
            roomType = "phong_tro",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Chỗ để xe", "Cho nuôi thú cưng"),
            imageUrls = emptyList(),
            address = "Khu đô thị ĐHQG, Linh Trung",
            district = "Thủ Đức",
            latitude = 10.873210,
            longitude = 106.801230,
            preferredGender = "any",
            minAge = 19,
            maxAge = 25,
            status = ListingStatus.ACTIVE,
            viewCount = 52,
            saveCount = 9,
            createdAt = BASE_TIME - 3600_000L * 24,
            updatedAt = BASE_TIME - 3600_000L * 7
        ),
        Listing(
            id = "listing_8",
            ownerId = "demo_linh",
            type = ListingType.SEEKING_ROOM,
            title = "Cần ghép nhóm nữ thuê căn hộ 2PN Quận 5 hoặc Quận 10",
            description = "Mình thích nấu ăn, ngủ trước 23h. Muốn tìm 1 bạn nữ cùng đi thuê căn hộ tầm 7-8tr chia đôi.",
            pricePerMonthVnd = 3_900_000L,
            depositVnd = 3_900_000L,
            areaSqm = 55.0,
            roomType = "can_ho",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Bếp riêng", "Máy giặt"),
            imageUrls = emptyList(),
            address = "Trần Hưng Đạo, Quận 5",
            district = "Quận 5",
            latitude = 10.757420,
            longitude = 106.674890,
            preferredGender = "female",
            minAge = 20,
            maxAge = 26,
            status = ListingStatus.ACTIVE,
            viewCount = 74,
            saveCount = 15,
            createdAt = BASE_TIME - 3600_000L * 18,
            updatedAt = BASE_TIME - 3600_000L * 3
        ),
        Listing(
            id = "listing_9",
            ownerId = "demo_huy",
            type = ListingType.SEEKING_ROOM,
            title = "Nhân viên IT tìm phòng yên tĩnh gần trung tâm Quận 1",
            description = "Làm việc giờ hành chính, sạch sẽ, không hút thuốc. Cần tìm phòng riêng trong nhà nguyên căn hoặc căn hộ.",
            pricePerMonthVnd = 4_800_000L,
            depositVnd = 4_800_000L,
            areaSqm = 30.0,
            roomType = "nha_nguyen_can",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Chỗ để xe", "Bảo vệ 24/7"),
            imageUrls = emptyList(),
            address = "Đa Kao, Quận 1",
            district = "Quận 1",
            latitude = 10.789110,
            longitude = 106.698760,
            preferredGender = "male",
            minAge = 22,
            maxAge = 30,
            status = ListingStatus.ACTIVE,
            viewCount = 39,
            saveCount = 6,
            createdAt = BASE_TIME - 3600_000L * 40,
            updatedAt = BASE_TIME - 3600_000L * 20
        ),
        // Demo user's own listings across all 4 statuses for "Tin của tôi"
        Listing(
            id = "listing_me_active",
            ownerId = DEMO_USER_ID,
            type = ListingType.SEEKING_ROOM,
            title = "Sinh viên KHTN tìm bạn nữ ở ghép khu vực Quận 5",
            description = "Mình gọn gàng, hay nấu ăn, không hút thuốc. Cần tìm bạn cùng thuê hoặc ở ghép phòng sạch sẽ gần trường.",
            pricePerMonthVnd = 3_200_000L,
            depositVnd = 3_200_000L,
            areaSqm = 24.0,
            roomType = "phong_tro",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Bếp riêng", "Giờ giấc tự do"),
            imageUrls = listOf(
                "https://images.unsplash.com/photo-1505693416388-ac5ce068fe85?w=800"
            ),
            address = "An Dương Vương, Phường 3",
            district = "Quận 5",
            latitude = 10.761150,
            longitude = 106.680120,
            preferredGender = "female",
            minAge = 19,
            maxAge = 25,
            status = ListingStatus.ACTIVE,
            viewCount = 46,
            saveCount = 8,
            createdAt = BASE_TIME - 3600_000L * 30,
            updatedAt = BASE_TIME - 3600_000L * 9
        ),
        Listing(
            id = "listing_me_draft",
            ownerId = DEMO_USER_ID,
            type = ListingType.HAS_ROOM,
            title = "Bản nháp: Phòng trọ gần chợ Bàn Cờ Quận 3",
            description = "Đang hoàn thiện hình ảnh phòng trước khi đăng chính thức.",
            pricePerMonthVnd = 3_500_000L,
            depositVnd = 3_500_000L,
            areaSqm = 20.0,
            roomType = "phong_tro",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh"),
            imageUrls = emptyList(),
            address = "Nguyễn Đình Chiểu, Quận 3",
            district = "Quận 3",
            latitude = 10.770410,
            longitude = 106.682450,
            preferredGender = "female",
            status = ListingStatus.DRAFT,
            viewCount = 0,
            saveCount = 0,
            createdAt = BASE_TIME - 3600_000L * 15,
            updatedAt = BASE_TIME - 3600_000L * 15
        ),
        Listing(
            id = "listing_me_hidden",
            ownerId = DEMO_USER_ID,
            type = ListingType.HAS_ROOM,
            title = "Phòng chung cư mini Phan Văn Trị, Gò Vấp",
            description = "Tạm ẩn do đang có lịch hẹn xem phòng.",
            pricePerMonthVnd = 2_900_000L,
            depositVnd = 2_900_000L,
            areaSqm = 26.0,
            roomType = "chung_cu_mini",
            currentOccupants = 1,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh", "Chỗ để xe"),
            imageUrls = emptyList(),
            address = "Phan Văn Trị, Phường 7",
            district = "Gò Vấp",
            latitude = 10.825600,
            longitude = 106.685200,
            preferredGender = "female",
            status = ListingStatus.HIDDEN,
            viewCount = 29,
            saveCount = 5,
            createdAt = BASE_TIME - 3600_000L * 72,
            updatedAt = BASE_TIME - 3600_000L * 48
        ),
        Listing(
            id = "listing_me_matched",
            ownerId = DEMO_USER_ID,
            type = ListingType.SEEKING_ROOM,
            title = "Tìm bạn ghép phòng khu Nguyễn Trãi Q5 (Đã tìm được)",
            description = "Đã ghép thành công qua Homie.",
            pricePerMonthVnd = 3_000_000L,
            depositVnd = 3_000_000L,
            areaSqm = 24.0,
            roomType = "phong_tro",
            currentOccupants = 2,
            maxOccupants = 2,
            amenities = listOf("Wifi", "Máy lạnh"),
            imageUrls = emptyList(),
            address = "Nguyễn Trãi, Quận 5",
            district = "Quận 5",
            latitude = 10.756800,
            longitude = 106.678900,
            preferredGender = "female",
            status = ListingStatus.MATCHED,
            viewCount = 103,
            saveCount = 17,
            createdAt = BASE_TIME - 3600_000L * 120,
            updatedAt = BASE_TIME - 3600_000L * 60
        )
    )

    val savedListings: List<SavedListing> = listOf(
        SavedListing(
            id = "${DEMO_USER_ID}_demo_listing",
            userId = DEMO_USER_ID,
            listingId = "demo_listing",
            note = "Gần KHTN Q5, hợp lối sống với Ngọc Linh — hẹn cuối tuần xem phòng",
            savedAt = BASE_TIME - 3600_000L * 3
        ),
        SavedListing(
            id = "${DEMO_USER_ID}_listing_4",
            userId = DEMO_USER_ID,
            listingId = "listing_4",
            note = "Cho nuôi mèo, cân nhắc nếu đi làm khu Bình Thạnh",
            savedAt = BASE_TIME - 3600_000L * 8
        )
    )

    val savedFilters: List<SavedFilter> = listOf(
        SavedFilter(
            id = "filter_q5_budget",
            userId = DEMO_USER_ID,
            name = "Nữ ở ghép Q5 dưới 4 triệu",
            type = ListingType.HAS_ROOM,
            minPriceVnd = 1_500_000L,
            maxPriceVnd = 4_000_000L,
            districts = listOf("Quận 5", "Quận 3"),
            preferredGender = "female",
            minCompatibilityPercent = 65,
            sortBy = ListingSortBy.RECOMMENDED,
            createdAt = BASE_TIME - 3600_000L * 24
        )
    )

    val searchHistory: List<String> = listOf(
        "Quận 5",
        "ban công",
        "nuôi mèo",
        "Bách khoa"
    )

    val viewHistory: List<ViewHistoryEntry> = listOf(
        ViewHistoryEntry(
            id = "${DEMO_USER_ID}_demo_listing",
            userId = DEMO_USER_ID,
            listingId = "demo_listing",
            viewedAt = BASE_TIME - 3600_000L * 2
        ),
        ViewHistoryEntry(
            id = "${DEMO_USER_ID}_listing_6",
            userId = DEMO_USER_ID,
            listingId = "listing_6",
            viewedAt = BASE_TIME - 3600_000L * 5
        )
    )

    val reports: List<Report> = listOf(
        Report(
            id = "report_seed_1",
            reporterId = DEMO_USER_ID,
            targetType = "listing",
            targetId = "listing_6",
            reason = "Nghi ngờ lừa đảo / yêu cầu chuyển cọc trước",
            description = "Giá căn hộ Quận 1 chỉ 1.2tr và yêu cầu chuyển khoản giữ chỗ trước khi xem nhà.",
            status = "reviewing",
            adminActionLog = "Hệ thống đã gắn cờ cảnh báo AI, đang chờ kiểm duyệt viên xác minh",
            createdAt = BASE_TIME - 3600_000L * 4
        )
    )
}
