# Lược đồ Cloud Firestore – Homie

Tài liệu này đồng bộ hoá tên collection và cấu trúc trường dữ liệu giữa cả 4 module. Toàn bộ hằng số tên collection được khai báo tại [`FirestoreCollections.kt`](../app/src/main/java/com/homie/app/core/data/FirestoreCollections.kt) và data class tại [`core/model/`](../app/src/main/java/com/homie/app/core/model/).

| Collection | Document ID | Module chính | Mô tả ngắn |
| :--- | :--- | :--- | :--- |
| `users` | `{uid}` | Identity & Trust | Hồ sơ người dùng, ảnh, vai trò (`user`/`admin`), trạng thái xác minh, `trustScore`, `fcmToken` |
| `lifestyle_profiles` | `{uid}` | Identity & Trust | Các chỉ số lối sống chuẩn hoá `[0.0..1.0]`, trọng số ưu tiên, ràng buộc cứng (giới tính, ngân sách, quận) |
| `verifications` | `{verificationId}` | Identity / Admin | Yêu cầu xác minh KYC: email sinh viên, số CCCD (OCR), ảnh CCCD 2 mặt + selfie, trạng thái duyệt |
| `blocks` | `{uid}_{blockedUid}` | Identity & Trust | Danh sách người dùng bị chặn |
| `notifications` | `{notificationId}` | Identity / All | Thông báo nhóm theo loại (`match`, `chat`, `appointment`, `household`, `system`), `deepLinkRoute` |
| `listings` | `{listingId}` | Listings & Discovery | Tin đăng (`has_room` / `seeking_room`), giá, diện tích, tiện ích, ảnh, toạ độ lat/lng, cờ cảnh báo AI |
| `saved_listings` | `{uid}_{listingId}` | Listings & Discovery | Tin đã lưu kèm ghi chú cá nhân |
| `saved_filters` | `{filterId}` | Listings & Discovery | Bộ lọc tìm kiếm yêu thích của người dùng |
| `view_history` | `{uid}_{listingId}` | Listings & Discovery | Lịch sử các tin đã xem gần đây |
| `swipes` | `{fromUid}_{toUid}` | Matching | Lịch sử vuốt (`like`, `pass`, `super_like`) |
| `match_requests` | `{requestId}` | Matching | Yêu cầu ghép đôi (`pending`, `accepted`, `declined`, `cancelled`) |
| `matches` | `{matchId}` | Matching | Cặp người dùng đã ghép thành công kèm `compatibilityScore` |
| `conversations` | `{conversationId}` | Matching | Cuộc hội thoại 1-1 hoặc chat nhóm Squad; subcollection `messages` chứa tin nhắn realtime |
| `appointments` | `{appointmentId}` | Matching | Lịch hẹn xem phòng, trạng thái xác nhận, check-in & kết quả |
| `squads` | `{squadId}` | Matching | Nhóm 2–4 người cùng tìm phòng; subcollection `squad_votes` để bỏ phiếu tin đăng |
| `reviews` | `{reviewId}` | Matching | Đánh giá 5 tiêu chí giữa người ở ghép / chủ phòng (cập nhật `users.trustScore`) |
| `ai_chats` | `{sessionId}` | Matching | Lịch sử trò chuyện với Trợ lý AI Homie (Gemini) |
| `households` | `{householdId}` | Co-living | Không gian phòng chung; chứa các collection/subcollection `agreements`, `expenses`, `settlements`, `chores`, `chore_logs`, `notes`, `shopping_items` |
| `reports` | `{reportId}` | Listings / Admin | Báo cáo tin đăng hoặc người dùng vi phạm kèm ảnh chứng cứ và nhật ký xử lý |
| `categories` | `{categoryId}` | Admin | Danh mục động (tiện ích, khu vực, câu hỏi lối sống) |
| `templates` | `{templateId}` | Admin | Mẫu thoả thuận ở ghép điện tử |

## Chi tiết trường: Swipe và AiChatMessage (Matching)

Hai data class nằm trong [`core/model/MatchingModels.kt`](../app/src/main/java/com/homie/app/core/model/MatchingModels.kt).

**`swipes/{fromUid}_{toUid}`** – `Swipe`

| Trường | Kiểu | Ghi chú |
| :--- | :--- | :--- |
| `id` | `String` | Bằng document ID `{fromUid}_{toUid}` |
| `fromUserId` | `String` | Người vuốt |
| `toUserId` | `String` | Người được vuốt |
| `action` | `String` | `like` \| `pass` \| `super_like` |
| `createdAt` | `Long` | Epoch millis |

**`ai_chats/{sessionId}/messages/{messageId}`** – `AiChatMessage`

| Trường | Kiểu | Ghi chú |
| :--- | :--- | :--- |
| `id` | `String` | Document ID của tin nhắn |
| `sessionId` | `String` | Phiên trò chuyện (mỗi người dùng một phiên) |
| `role` | `String` | `user` \| `assistant` |
| `content` | `String` | Nội dung tin nhắn |
| `createdAt` | `Long` | Epoch millis |

## Chi tiết trường bổ sung: Co-living & Admin

- **`households/{hid}/notes/{noteId}`** – `HouseholdNote`: `id`, `householdId`, `authorId`, `content`, `isPinned`, `createdAt`.
- **`households/{hid}/polls/{pollId}`** – `HouseholdPoll`: `id`, `householdId`, `question`, `options` (`List<String>`), `votesByUser` (`Map<String, Int>`), `createdAt`.
- **`households/{hid}/shopping_items/{itemId}`** – `ShoppingItem`: `id`, `householdId`, `name`, `quantity`, `isChecked`, `addedByUserId`, `createdAt`.
- **`households/{hid}/settlements/{settlementId}`** – `Settlement`: `id`, `householdId`, `fromUserId`, `toUserId`, `amountVnd`, `settledAt`.
- **`households/{hid}/chore_logs/{logId}`** – `ChoreLog`: `id`, `householdId`, `choreId`, `choreTitle`, `completedByUserId`, `proofImageUrl`, `completedAt`.
- **`households/{hid}/agreements/{agreementId}`** – `RoommateAgreement`: trường `signaturesByUser` lưu chữ ký điện tử dạng chuỗi nét vẽ vector chuẩn hoá (`0..1`, phân tách nét bằng `|`, điểm bằng `;`), hoạt động trên Spark Plan không cần Firebase Storage.
- **`categories/{categoryId}`** – `AdminCategory`: `id`, `type` (`amenity` \| `district` \| `lifestyle_question`), `name`, `isActive`.
- **`templates/{templateId}`** – `AgreementTemplate`: `id`, `name`, `description`, `defaultUtilitySplitRule`, `defaultQuietHours`, `defaultOvernightGuestPolicy`, `defaultPetPolicy`.
