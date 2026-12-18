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

## Matching trên Firestore: id và trường thực tế

Cài đặt nằm ở [`feature/matching/data/firestore/`](../app/src/main/java/com/homie/app/feature/matching/data/firestore/). Luật truy cập ở [`firestore.rules`](../firestore.rules), chỉ mục ở [`firestore.indexes.json`](../firestore.indexes.json), test luật ở [`firebase/`](../firebase/) (chạy trên emulator, project `demo-homie`). Mọi thời gian là `Long` epoch millis. Id của cặp `{sortedA}_{sortedB}` là hai uid xếp tăng dần theo chuỗi, nối bằng `_`.

| Đường dẫn | Id | Trường chính | Ai tạo / sửa |
| :--- | :--- | :--- | :--- |
| `swipes/{from}_{to}` | `{fromUid}_{toUid}` | `id`, `fromUserId`, `toUserId`, `action` (`like`/`pass`/`super_like`), `createdAt` | `from` tạo; chỉ `from` xoá (hoàn tác) và chỉ khi cặp chưa có match; không sửa |
| `match_requests/{id}` | `req_{from}_{to}_{swipe.createdAt}` (từ lượt vuốt) hoặc id tuỳ ý | `id`, `fromUserId`, `toUserId`, `listingId`, `compatibilityScore`, `message`, `status`, `createdAt` | Người gửi tạo `pending`, chỉ người gửi chuyển `cancelled`, chỉ người nhận chuyển `accepted`/`declined`, đều chỉ khi đang `pending`; không xoá |
| `matches/match_{sortedA}_{sortedB}` | `match_{sortedA}_{sortedB}` | `id`, `userIds` (2 uid đã sắp xếp), `listingId`, `compatibilityScore`, `createdAt`, `requestId` (nếu từ yêu cầu được chấp nhận) | Thành viên tạo khi bên kia đã `like`/`super_like` mình, hoặc `requestId` trỏ tới yêu cầu `pending` được chuyển `accepted` trong cùng commit; thành viên xoá (unmatch); không sửa |
| `conversations/conv_{sortedA}_{sortedB}` | `conv_{sortedA}_{sortedB}` | `id`, `participantIds`, `isGroup` (`false`), `squadId`, `title`, `lastMessage`, `lastMessageTimestamp`, `unreadCountByUser` | Tạo cùng commit với match (luật dùng `existsAfter`); người tham gia chỉ sửa `lastMessage`, `lastMessageTimestamp` |
| `conversations/{id}/messages/{autoId}` | id tự sinh | `id`, `conversationId`, `senderId`, `type` (`text`), `content`, `mediaUrl`, `sharedListingId`, `isRecalled`, `seenBy`, `createdAt` | Người tham gia gửi với `senderId` là chính mình; chỉ người gửi thu hồi (`isRecalled=true`, `content=""`); không xoá |
| `appointments/{autoId}` | id tự sinh | `id`, `listingId`, `hostUserId`, `guestUserId`, `scheduledAt`, `location`, `note`, `status`, `checkedIn`, `outcomeNote` | Guest tạo `pending` với giờ ở tương lai; host xác nhận; một trong hai huỷ (`pending`/`confirmed`) hoặc hoàn tất (`confirmed`, `outcomeNote` không rỗng) |
| `squads/{autoId}` | id tự sinh | `id`, `name`, `leaderId`, `memberIds` (2-4, không trùng, gồm trưởng nhóm), `targetBudgetVnd`, `targetDistricts`, `pinnedListingIds`, `status`, `createdAt` | Trưởng nhóm tạo; thành viên ghim thêm đúng 1 tin mỗi lần |
| `squads/{id}/squad_votes/{voterUid}` | uid người bỏ phiếu | `voterId`, `listingId` (phải đã được ghim), `createdAt` | Chỉ chính thành viên đó ghi; bỏ phiếu lại là ghi đè nên mỗi người một phiếu |
| `reviews/{fromUserId}_{targetUserId}` | `{fromUserId}_{targetUserId}` | `id`, `fromUserId`, `targetUserId`, 5 trường `*Rating` (số nguyên 1-5), `comment`, `reply`, `createdAt` | Tác giả tạo, không đánh giá chính mình; mỗi cặp người đánh giá - người được đánh giá chỉ một đánh giá (id cố định, chỉ tạo); không sửa, không xoá; điểm trung bình tính khi đọc, `users.trustScore` chưa được ghi |
| `ai_chats/{uid}/messages/{autoId}` | id tự sinh | `id`, `sessionId` (= uid), `role` (`user`/`assistant`), `content`, `createdAt` | Chỉ chủ sở hữu đọc/ghi; 20 tin gần nhất làm ngữ cảnh cho Gemini |

Ghi chú:

- Khoá `users` và `lifestyle_profiles` chỉ có luật tối thiểu (đã đăng nhập thì đọc, chủ sở hữu ghi); module Identity sẽ siết lại. Collection chưa có luật bị từ chối mặc định.
- Gợi ý ghép đọc tối đa 200 `users` phía client rồi chấm điểm bằng `CompatibilityCalculator`.
- Các truy vấn cần chỉ mục composite (khai báo trong `firestore.indexes.json`): `swipes` (`fromUserId`, `createdAt` giảm), `match_requests` (`toUserId` hoặc `fromUserId`, `createdAt` giảm), `matches` (`userIds` array-contains, `createdAt` giảm), `squads` (`memberIds` array-contains, `createdAt` giảm), `reviews` (`targetUserId`, `createdAt` giảm).
- Giới hạn đã biết: sau khi huỷ ghép (unmatch), người dùng vẫn có thể tạo lại match nếu bên kia từng `like` họ, vì luật chỉ kiểm tra lượt `like` còn tồn tại.
- Giới hạn đã biết (PII): mọi người dùng đã đăng nhập đọc được mọi tài liệu `users/{uid}`, gồm `email`, `phoneNumber`, `fcmToken`; việc tách PII sang tài liệu riêng chờ module Identity. Luật `users` đã chặn tự ghi `role`, `verificationStatus`, `badges`, `trustScore` (tạo: không có hoặc bằng mặc định của `User`; sửa: không đổi).
- Giới hạn đã biết (đọc tài liệu chưa tồn tại): `get` một swipe, match, conversation hoặc request chưa tồn tại chỉ được phép khi id chứa uid của người gọi; appointment và squad (id tự sinh) không đọc được khi chưa tồn tại.
- Giới hạn đã biết (`awaitAck`): một lần ghi không nhận phản hồi từ server trong 4 giây được coi là thành công (ghi offline không bao giờ hoàn tất), nên nếu server từ chối muộn thì thay đổi cục bộ bị hoàn lại mà không báo lỗi.

## Chi tiết trường bổ sung (Co-living & Admin)

- `households/{hid}/notes/{noteId}` (`HouseholdNote`): `id`, `householdId`, `authorId`, `content`, `isPinned`, `createdAt`.
- `households/{hid}/polls/{pollId}` (`HouseholdPoll`): `id`, `householdId`, `question`, `options`, `votesByUser` (`Map<String, Int>`), `createdAt`.
- `households/{hid}/shopping_items/{itemId}` (`ShoppingItem`): `id`, `householdId`, `name`, `quantity`, `isChecked`, `addedByUserId`, `createdAt`.
- `households/{hid}/settlements/{settlementId}` (`Settlement`): `id`, `householdId`, `fromUserId`, `toUserId`, `amountVnd`, `settledAt`.
- `households/{hid}/chore_logs/{logId}` (`ChoreLog`): `id`, `householdId`, `choreId`, `choreTitle`, `completedByUserId`, `proofImageUrl`, `completedAt`.
- `households/{hid}/agreements/{agreementId}` (`RoommateAgreement`): `signaturesByUser` lưu chuỗi tọa độ nét vẽ chuẩn hoá (`0..1`, phân tách nét bằng `|`, điểm bằng `;`), không cần Firebase Storage.
- `categories/{categoryId}` (`AdminCategory`): `id`, `type` (`amenity` \| `district` \| `lifestyle_question`), `name`, `isActive`.
- `templates/{templateId}` (`AgreementTemplate`): `id`, `name`, `description`, `defaultUtilitySplitRule`, `defaultQuietHours`, `defaultOvernightGuestPolicy`, `defaultPetPolicy`.
