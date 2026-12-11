**CSC13009 – Mobile Application Development**

**Project Proposal**

1. **Information**

**Group ID: 09**

**Project name:** Homie – Ứng dụng tìm người ở ghép thông minh

**Members:** 

| ID | Student ID | Full name |
| :---- | :---- | :---- |
| 1 | 23120292 | Nguyễn Quốc Lộc |
| 2 | 23120321 | Lâm Nhật Phong |
| 3 | 23120322 | Lê Thanh Phong |
| 4 | 24120463 | Nguyễn Hồ Quang Tiến |

2. **Project Introduction**

- **Tên ứng dụng:** Homie – "Tìm đúng người, sống đúng chỗ". Ứng dụng Android giúp sinh viên và người đi làm trẻ tìm **người ở ghép phù hợp** (nhà trọ, chung cư mini, căn hộ) và quản lý cuộc sống chung sau khi dọn về ở cùng nhau.

- **Bối cảnh & vấn đề:** Tại TP.HCM và các thành phố lớn, giá thuê nhà tăng nhanh khiến ở ghép trở thành lựa chọn phổ biến của sinh viên và người mới đi làm. Tuy nhiên, việc tìm bạn ở ghép hiện nay chủ yếu diễn ra trên các hội nhóm Facebook, Zalo với nhiều hạn chế:

  * Tin đăng trôi nhanh, không có bộ lọc theo giá, khu vực, khoảng cách tới trường/công ty.

  * Không có cách nào biết người kia có **hợp lối sống** với mình không (giờ giấc, vệ sinh, hút thuốc, thú cưng, bạn bè qua chơi…), dẫn đến mâu thuẫn sau khi ở chung.

  * Thiếu cơ chế xác minh danh tính, dễ gặp lừa đảo tiền cọc hoặc người ở ghép không đáng tin.

  * Sau khi tìm được người, mọi thoả thuận (tiền phòng, điện nước, việc nhà) đều bằng miệng, không có công cụ hỗ trợ nên dễ phát sinh tranh cãi.

- **Mục tiêu của ứng dụng:**

  * Kết nối người **có phòng cần tìm người ở ghép** và người **đang tìm phòng ở ghép** thông qua tin đăng có cấu trúc, bản đồ và bộ lọc mạnh.

  * Ghép đôi dựa trên **điểm tương thích lối sống** được tính từ bộ câu hỏi lối sống, giúp giảm rủi ro "ở chung mới biết không hợp".

  * Xây dựng **niềm tin** bằng xác minh danh tính (email sinh viên, CCCD), huy hiệu uy tín và hệ thống đánh giá hai chiều.

  * Đồng hành **sau khi ghép**: thoả thuận ở ghép điện tử, chia chi phí chung, lịch việc nhà, bảng tin phòng – biến Homie thành "trợ lý sống chung" chứ không chỉ là nơi đăng tin.

  * Ứng dụng **AI (Gemini)** để gợi ý người phù hợp, tóm tắt hồ sơ, soạn tin nhắn làm quen và cảnh báo tin đăng có dấu hiệu lừa đảo.

- **Đối tượng người dùng:** sinh viên các trường đại học, người đi làm trẻ (22–30 tuổi) thuê trọ tại các thành phố lớn; chủ phòng/người đang thuê muốn tìm thêm người ở ghép; quản trị viên hệ thống (Admin).

- **Điểm khác biệt so với các ứng dụng hiện có** (Phongtro123, Ohana, Facebook Groups): các nền tảng hiện tại tập trung vào "tìm phòng"; Homie tập trung vào "tìm **người**", có điểm tương thích, hỗ trợ lập nhóm ở ghép cùng đi thuê, và tiếp tục có giá trị sau khi dọn vào ở chung.

3. **Project description**

- **Mô tả tổng quan:** Homie là ứng dụng Android giúp người dùng đăng tin, tìm kiếm và ghép đôi với người ở ghép phù hợp, sau đó cùng quản lý cuộc sống chung. Ứng dụng có 2 vai trò chính: **Người dùng** (vừa có thể đăng tin, vừa có thể tìm kiếm) và **Admin**.

- **Hành trình người dùng chính (user journey):**

  * **Trước khi ghép:** Đăng ký → làm bộ câu hỏi lối sống → xác minh danh tính → đăng tin "có phòng" hoặc "tìm phòng" → khám phá tin đăng/bản đồ hoặc vuốt thẻ Match Explorer → xem điểm tương thích → nhắn tin → hẹn lịch xem phòng.

  * **Khi quyết định ở ghép:** tạo Nhóm ở ghép (Squad) → ký Thoả thuận ở ghép điện tử → kích hoạt "Không gian phòng" (Household).

  * **Sau khi ghép:** chia chi phí điện/nước/tiền phòng, phân công việc nhà, bảng tin phòng, nhắc hạn đóng tiền → đánh giá bạn ở ghép khi kết thúc.

- **Công nghệ dự kiến:** Android native (Kotlin, Jetpack Compose, Material Design 3); Firebase làm backend (Authentication, Cloud Firestore, Storage, Cloud Messaging); Google Maps SDK cho bản đồ và vị trí; Gemini API cho các tính năng AI và ML Kit (Text Recognition) để tự đọc số CCCD khi xác minh. Mã nguồn quản lý trên GitHub

- **Mô hình dữ liệu chính:**

  * **users**: thông tin cá nhân, ảnh, trạng thái xác minh, trust score, cài đặt riêng tư.

  * **lifestyle\_profiles**: câu trả lời bộ câu hỏi lối sống (giờ ngủ/dậy, mức độ sạch sẽ, hút thuốc, thú cưng, nấu ăn, khách đến chơi, ngân sách, khu vực mong muốn, trọng số ưu tiên).

  * **listings**: tin đăng (loại: có phòng / tìm phòng), giá, diện tích, tiện ích, ảnh, toạ độ, tiêu chí bạn ở ghép, trạng thái, lượt xem.

  * **matches / match\_requests**: cặp người dùng, điểm tương thích, trạng thái (pending / accepted / declined).

  * **conversations / messages**: chat 1-1 và chat nhóm, loại tin nhắn (text, ảnh, vị trí, tin đăng được chia sẻ).

  * **squads**: nhóm ở ghép cùng tìm phòng, thành viên, bỏ phiếu chọn phòng.

  * **households**: không gian phòng sau khi ghép – agreements, expenses, chores, notes.

  * **appointments, reviews, reports, notifications**: lịch hẹn xem phòng, đánh giá, báo cáo vi phạm, thông báo.

- **Thuật toán điểm tương thích:** mỗi tiêu chí lối sống được quy về thang 0–1, tính khoảng cách có trọng số (người dùng tự đặt mức "quan trọng" cho từng tiêu chí), kết hợp các ràng buộc cứng (giới tính, ngân sách, khu vực). Điểm cuối hiển thị dạng phần trăm kèm phần giải thích "hợp ở đâu / khác ở đâu" do Gemini sinh ra.

- **Kế hoạch thực hiện (dự kiến):**

| Thời gian | Công việc |
| :---- | :---- |
| Tuần 4–5 | Hoàn thiện proposal, thiết kế UI/UX trên Figma, thiết kế CSDL Firestore, dựng khung dự án Android và cấu hình Firebase. |
| Tuần 6–8 | Module tài khoản & hồ sơ, bộ câu hỏi lối sống, đăng tin & tìm kiếm, bản đồ. |
| Tuần 9–11 | Ghép đôi (Match Explorer), chat realtime, lịch hẹn, nhóm ở ghép, thông báo đẩy. |
| Tuần 12–13 | Thoả thuận điện tử, chia chi phí, việc nhà, bảng tin phòng, Admin dashboard, tích hợp AI. |
| Tuần 14–15 | Kiểm thử, sửa lỗi, tối ưu hiệu năng, quay video demo, viết báo cáo và thuyết trình. |

4. **Features**

Nhóm có 4 thành viên, mỗi thành viên phụ trách một module gồm **7 màn hình chức năng chính**, mỗi màn hình đều có hiển thị và tương tác dữ liệu (CRUD) với Firestore. Tổng cộng **28 màn hình**. Các tính năng dùng chung (điều hướng, giao diện, cấu hình Firebase) được cả nhóm cùng xây dựng ở giai đoạn đầu.

1) **Thành viên 1 – MSSV 23120292 – Module Tài khoản, Hồ sơ & Niềm tin (Identity & Trust)**

| STT | Màn hình | Mô tả chức năng & tương tác dữ liệu | Dữ liệu / CRUD |
| :---- | :---- | :---- | :---- |
| 1 | Onboarding & Đăng ký / Đăng nhập | Màn hình giới thiệu (3 trang vuốt), đăng ký/đăng nhập bằng Email-mật khẩu, Google, số điện thoại (OTP). Quên mật khẩu, xác thực email. Sau đăng ký lần đầu tạo document user và điều hướng sang bộ câu hỏi lối sống. | users Create / Read |
| 2 | Bộ câu hỏi lối sống (Lifestyle Quiz) | Wizard nhiều bước: giờ ngủ/dậy, mức sạch sẽ, hút thuốc, thú cưng, nấu ăn, khách đến chơi, ngân sách, khu vực mong muốn; mỗi tiêu chí có thanh "mức độ quan trọng". Có thể làm lại bất cứ lúc nào; kết quả dùng để tính điểm tương thích. | lifestyle\_profiles Create / Update |
| 3 | Hồ sơ cá nhân (My Profile) | Xem và chỉnh sửa ảnh đại diện, bộ ảnh (tối đa 6), giới thiệu bản thân, trường/công ty, sở thích (tags), huy hiệu đã đạt; xem trước hồ sơ dưới góc nhìn người khác; tải ảnh lên Storage. | users Read / Update / Delete ảnh |
| 4 | Xác minh danh tính (KYC) | Xác minh email sinh viên (@student…), chụp CCCD 2 mặt (ML Kit tự đọc số CCCD và họ tên), chụp selfie để Admin đối chiếu; theo dõi trạng thái chờ duyệt / đã duyệt / từ chối kèm lý do; hiển thị huy hiệu "Đã xác minh" và Trust Score. | verifications Create / Read |
| 5 | Hồ sơ người dùng khác & Điểm tương thích | Xem hồ sơ công khai của người khác, điểm tương thích (%) và biểu đồ radar so sánh từng tiêu chí, phần giải thích do AI sinh ("Cả hai đều ngủ sớm, khác nhau về nuôi thú cưng…"); nút Gửi yêu cầu ghép, Nhắn tin, Chặn, Báo cáo. | users, lifestyle\_profiles, match\_requests Read / Create |
| 6 | Trung tâm thông báo | Danh sách thông báo theo nhóm (ghép đôi, tin nhắn, lịch hẹn, hệ thống), đánh dấu đã đọc / xoá / xoá tất cả, mở đúng màn hình liên quan (deep-link); nhận push qua FCM, hiển thị badge số chưa đọc. | notifications Read / Update / Delete |
| 7 | Cài đặt & Quyền riêng tư | Ẩn/hiện hồ sơ khỏi tìm kiếm, danh sách người đã chặn (bỏ chặn), bật/tắt từng loại thông báo, ngôn ngữ, Dark mode, đổi mật khẩu, xuất dữ liệu, xoá tài khoản (xoá toàn bộ dữ liệu liên quan). | users.settings, blocks Read / Update / Delete |

2) **Thành viên 2 – MSSV 23120321 – Module Tin đăng & Khám phá (Listings & Discovery)**

| STT | Màn hình | Mô tả chức năng & tương tác dữ liệu | Dữ liệu / CRUD |
| :---- | :---- | :---- | :---- |
| 1 | Trang chủ / Khám phá (Home Feed) | Feed tin đăng được xếp hạng theo điểm tương thích và khoảng cách; chuyển đổi 2 tab "Có phòng – tìm người" và "Tìm phòng – tìm bạn"; chip lọc nhanh (giá, khu vực, giới tính); kéo để làm mới, cuộn vô hạn (phân trang Firestore); lưu nhanh tin. | listings Read, saved\_listings Create |
| 2 | Tạo / Chỉnh sửa tin đăng | Wizard 4 bước: loại tin → thông tin phòng (giá, diện tích, số người, tiện ích, ảnh tối đa 10, chọn vị trí bằng Places autocomplete hoặc ghim trên bản đồ) → tiêu chí bạn ở ghép (giới tính, độ tuổi, lối sống) → xem trước & đăng. Lưu nháp, chỉnh sửa tin đã đăng. | listings Create / Update |
| 3 | Chi tiết tin đăng | Gallery ảnh toàn màn hình, thông tin phòng, bản đồ vị trí, khoảng cách tới trường/công ty của tôi (tính theo toạ độ) và thời gian di chuyển ước tính, chi phí ước tính mỗi tháng/người, thẻ chủ tin với điểm tương thích; nút Nhắn tin, Hẹn xem phòng, Lưu, Chia sẻ, Báo cáo; tin tương tự. | listings, users Read; views Update |
| 4 | Tìm kiếm & Bộ lọc nâng cao | Tìm theo từ khoá, khoảng giá (range slider), bán kính quanh địa điểm, loại chỗ ở, tiện ích, giới tính, điểm tương thích tối thiểu; sắp xếp theo giá / mới nhất / gần nhất / tương thích nhất; lưu bộ lọc yêu thích và lịch sử tìm kiếm. | listings Read; saved\_filters Create / Delete |
| 5 | Bản đồ tin đăng (Map View) | Google Maps với marker hiển thị giá, gom cụm (clustering) khi thu nhỏ, bottom sheet xem nhanh tin khi chạm marker, vẽ vòng bán kính quanh trường/công ty, lớp "heatmap giá thuê" theo khu vực, nút "Tìm quanh đây". | listings (geo query) Read |
| 6 | Tin của tôi & Tin đã lưu | Quản lý tin đã đăng: tab Đang hiển thị / Nháp / Đã ẩn / Đã tìm được; thống kê lượt xem, lượt lưu, lượt liên hệ; thao tác ẩn, gia hạn, đánh dấu đã tìm được, xoá. Tab Đã lưu: danh sách, bỏ lưu, ghi chú riêng cho từng tin. | listings, saved\_listings Read / Update / Delete |
| 7 | Báo cáo tin đăng & Lịch sử xem | Gửi báo cáo tin giả / lừa đảo / sai thông tin kèm ảnh chứng cứ, theo dõi trạng thái xử lý; danh sách tin đã xem gần đây, xoá lịch sử. Tin bị AI gắn cờ nghi ngờ (giá quá rẻ, ảnh trùng lặp) sẽ hiển thị cảnh báo. | reports Create / Read; view\_history CRUD |

3) **Thành viên 3 – MSSV 23120322 – Module Ghép đôi & Giao tiếp (Matching & Communication)**

| STT | Màn hình | Mô tả chức năng & tương tác dữ liệu | Dữ liệu / CRUD |
| :---- | :---- | :---- | :---- |
| 1 | Match Explorer (vuốt thẻ) | Thẻ người ở ghép tiềm năng theo kiểu vuốt: ảnh, điểm tương thích, 3 điểm chung nổi bật; vuốt phải \= thích, trái \= bỏ qua, lên \= siêu thích; hoàn tác; bộ lọc nhanh. Khi cả hai cùng thích → màn hình "It's a Match" mở chat. | swipes Create; matches Create; users Read |
| 2 | Danh sách ghép đôi & Yêu cầu | Tab Đã ghép / Yêu cầu nhận / Yêu cầu gửi; chấp nhận, từ chối, thu hồi yêu cầu; huỷ ghép; hiển thị điểm tương thích và tin đăng liên quan; đếm số yêu cầu mới. | match\_requests, matches Read / Update / Delete |
| 3 | Chat 1-1 realtime | Nhắn tin thời gian thực (Firestore snapshot), gửi ảnh, vị trí, chia sẻ tin đăng dạng card, trạng thái đang nhập / đã xem, thu hồi tin nhắn, gợi ý câu mở đầu do AI sinh theo hồ sơ hai bên, chặn người dùng ngay trong chat. | conversations, messages Create / Read / Update / Delete |
| 4 | Lịch hẹn xem phòng | Tạo lịch hẹn từ chat hoặc tin đăng (ngày giờ, địa điểm, ghi chú), bên kia xác nhận / đề xuất giờ khác; lịch dạng calendar \+ danh sách; nhắc trước 1 giờ bằng thông báo đẩy; check-in khi tới nơi; ghi kết quả sau buổi xem. | appointments Create / Read / Update / Delete |
| 5 | Nhóm ở ghép (Squad) | Lập nhóm 2–4 người cùng đi tìm phòng: mời từ danh sách match, chat nhóm, bảng ghim các tin đăng ứng viên, bỏ phiếu chọn phòng, tổng hợp ngân sách & tiêu chí chung của nhóm; khi chốt phòng → chuyển thành Household. | squads, squad\_votes, messages CRUD |
| 6 | Đánh giá & Nhận xét | Sau khi kết thúc ở ghép hoặc xem phòng: đánh giá bạn ở ghép / chủ phòng theo 5 tiêu chí (sạch sẽ, đúng giờ, tôn trọng…), viết nhận xét, ảnh; xem danh sách đánh giá nhận được, phản hồi đánh giá; điểm trung bình cập nhật vào Trust Score. | reviews Create / Read / Update / Delete |
| 7 | Trợ lý AI Homie | Chatbot (Gemini) hỗ trợ: tư vấn khu vực & mức giá, kiểm tra một tin đăng có dấu hiệu lừa đảo, tóm tắt hồ sơ người ghép, soạn tin nhắn làm quen, giải thích điều khoản thoả thuận; lưu lịch sử hội thoại, xoá hội thoại. | ai\_chats Create / Read / Delete |

4) **Thành viên 4 – MSSV 24120463 – Module Sống chung & Quản trị (Co-living & Admin)**

| STT | Màn hình | Mô tả chức năng & tương tác dữ liệu | Dữ liệu / CRUD |
| :---- | :---- | :---- | :---- |
| 1 | Thoả thuận ở ghép điện tử | Chọn mẫu thoả thuận, điền điều khoản (tiền phòng, cọc, cách chia điện nước, giờ yên tĩnh, khách qua đêm, thú cưng…), mỗi thành viên xem và ký điện tử (vẽ chữ ký), lưu phiên bản, xuất PDF chia sẻ; sửa đổi phải được tất cả đồng ý lại. | agreements Create / Read / Update |
| 2 | Chi tiêu chung (Split Expenses) | Thêm khoản chi (tiền phòng, điện, nước, wifi, đồ dùng) với ảnh hoá đơn, chọn cách chia (đều / theo tỉ lệ / tuỳ chỉnh); bảng "ai nợ ai" tự tính; đánh dấu đã thanh toán; biểu đồ chi tiêu theo tháng & theo loại; nhắc hạn đóng tiền phòng. | expenses, settlements CRUD |
| 3 | Lịch việc nhà (Chores) | Tạo công việc (dọn vệ sinh, đổ rác, mua đồ…) lặp theo tuần, phân công luân phiên tự động, lịch theo tuần, nhắc việc, đánh dấu hoàn thành có ảnh, bảng xếp hạng "người chăm nhất" trong tháng. | chores, chore\_logs CRUD |
| 4 | Bảng tin phòng (Household Board) | Không gian chung của phòng: nội quy ghim, ghi chú/ thông báo (ví dụ "cuối tuần mình về quê"), danh sách mua sắm chung tick được, bình chọn nhanh, thông tin phòng (địa chỉ, chủ nhà, ngày đóng tiền), quản lý thành viên (mời / rời phòng). | households, notes, shopping\_items CRUD |
| 5 | Admin – Dashboard thống kê | Màn hình tổng quan cho Admin: số người dùng mới, tin đăng mới, số match, số báo cáo theo ngày/tuần/tháng (biểu đồ), tỉ lệ xác minh, khu vực có nhiều tin nhất; lọc theo khoảng thời gian. | users, listings, matches, reports Read (aggregate) |
| 6 | Admin – Duyệt xác minh & Xử lý báo cáo | Hàng đợi KYC: xem ảnh CCCD/selfie, duyệt hoặc từ chối kèm lý do; hàng đợi báo cáo: xem tin/người bị báo cáo, ẩn tin, cảnh cáo, khoá tài khoản tạm thời / vĩnh viễn, ghi nhật ký xử lý; gửi thông báo cho người liên quan. | verifications, reports, users Read / Update |
| 7 | Admin – Quản lý người dùng & tin đăng | Danh sách người dùng và tin đăng có tìm kiếm, lọc theo trạng thái; xem chi tiết, chỉnh sửa, ẩn/hiện, xoá; quản lý danh mục (tiện ích, khu vực, mẫu thoả thuận, câu hỏi lối sống) để cấu hình app mà không cần cập nhật mã nguồn. | users, listings, categories, templates CRUD |

**Tính năng dùng chung (cả nhóm):** thiết kế giao diện trên Figma, cấu trúc dự án và điều hướng giữa các màn hình, thiết kế CSDL Firestore, hàm tính điểm tương thích, thông báo đẩy, Dark mode, kiểm thử và demo.

5. **References**

- Android Developers – Jetpack Compose documentation: https\://developer.android.com/jetpack/compose

- Android Developers – Guide to app architecture (MVVM, Clean Architecture): https\://developer.android.com/topic/architecture

- Firebase documentation (Authentication, Cloud Firestore, Storage, Cloud Messaging): https\://firebase.google.com/docs

- Google Maps Platform – Maps SDK for Android, Places API: https\://developers.google.com/maps/documentation/android-sdk

- Google AI for Developers – Gemini API trên Android: https\://ai.google.dev/gemini-api/docs

- ML Kit – Text Recognition & Face Detection: https\://developers.google.com/ml-kit

- Material Design 3 Guidelines: https\://m3.material.io

- Kotlin Coroutines & Flow documentation: https\://kotlinlang.org/docs/coroutines-overview.html

- Bill Phillips, Chris Stewart, Kristin Marsicano – Android Programming: The Big Nerd Ranch Guide (5th Edition), 2022\.

- Philipp Lackner – Android & Jetpack Compose tutorials (YouTube): https\://www\.youtube.com/@PhilippLackner

- Now in Android – mã nguồn mẫu kiến trúc Android hiện đại (GitHub): https\://github.com/android/nowinandroid

- Khảo sát ứng dụng tương tự: Ohana (Việt Nam), Phongtro123, Roomster, SpareRoom, Badi, Splitwise (chia chi phí).

