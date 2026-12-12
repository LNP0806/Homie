# Homie – Ứng dụng tìm người ở ghép thông minh

> **"Tìm đúng người, sống đúng chỗ"** — Đồ án môn học **CSC13009 – Mobile Application Development** (Nhóm 09).

Homie là ứng dụng Android kết nối sinh viên và người đi làm trẻ tìm **người ở ghép phù hợp lối sống** dựa trên điểm tương thích có trọng số, xác minh danh tính (KYC), ghép đôi/chat thời gian thực và tiếp tục hỗ trợ quản lý cuộc sống chung (thoả thuận điện tử, chia chi phí, lịch việc nhà, bảng tin phòng).

---

## Thành viên nhóm (Group 09)

| STT | MSSV | Họ và tên | Module phụ trách | Package |
| :-- | :--- | :-------- | :--------------- | :------ |
| 1 | 23120292 | Nguyễn Quốc Lộc | Identity & Trust (7 màn hình) | `feature/identity` |
| 2 | 23120321 | Lâm Nhật Phong | Listings & Discovery (7 màn hình) | `feature/listings` |
| 3 | 23120322 | Lê Thanh Phong | Matching & Communication (7 màn hình) | `feature/matching` |
| 4 | 24120463 | Nguyễn Hồ Quang Tiến | Co-living & Admin (7 màn hình) | `feature/coliving`, `feature/admin` |

Chi tiết đề xuất xem tại [Proposal-Mobile.md](Proposal-Mobile.md) và lược đồ Firestore tại [docs/FIRESTORE_SCHEMA.md](docs/FIRESTORE_SCHEMA.md).

---

## Công nghệ sử dụng

- **Ngôn ngữ & UI:** Kotlin, Jetpack Compose, Material Design 3 (Light & Dark Mode)
- **Kiến trúc:** MVVM + Clean Architecture (Single-module `:app` chia package theo feature)
- **Dependency Injection:** Hilt + KSP
- **Điều hướng:** Jetpack Navigation Compose (28 routes + 5 Bottom Navigation tabs)
- **Backend & AI:** Firebase (Authentication, Cloud Firestore, Storage, Cloud Messaging, Firebase AI / Gemini)
- **Bản đồ & OCR:** Google Maps Compose SDK, Places / Location Services, ML Kit Text Recognition (đọc CCCD)
- **Tiện ích:** Kotlin Coroutines & Flow, Coil 3, DataStore Preferences

---

## Cấu trúc thư mục

```text
Homie/
├── app/
│   ├── src/main/java/com/homie/app/
│   │   ├── HomieApplication.kt
│   │   ├── MainActivity.kt
│   │   ├── MainViewModel.kt
│   │   ├── core/
│   │   │   ├── data/          # FirestoreCollections, UserPreferencesRepository
│   │   │   ├── di/            # AppModule (Hilt)
│   │   │   ├── domain/        # CompatibilityCalculator, AppResult
│   │   │   ├── model/         # Shared Firestore data classes
│   │   │   └── ui/            # Material 3 Theme & reusable components
│   │   ├── navigation/        # HomieRoutes (28 routes) & HomieNavHost
│   │   └── feature/
│   │       ├── identity/      # Member 1 (23120292)
│   │       ├── listings/      # Member 2 (23120321)
│   │       ├── matching/      # Member 3 (23120322)
│   │       ├── coliving/      # Member 4 (24120463)
│   │       └── admin/         # Member 4 (24120463)
│   └── google-services.json.example
├── docs/
│   └── FIRESTORE_SCHEMA.md
├── Proposal-Mobile.md
├── CONTRIBUTING.md
└── local.properties.example
```

---

## Hướng dẫn cài đặt môi trường (Local Setup)

### 1. Yêu cầu hệ thống
- **Android Studio** hỗ trợ AGP `9.4+` và Gradle `9.6+`
- **JDK 17+** (khuyến nghị JDK 21)
- **Android SDK 36** (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`)

### 2. Clone dự án
```bash
git clone https://github.com/LNP0806/Homie.git
cd Homie
git checkout develop
```

### 3. Cấu hình API Keys (`local.properties`)
Sao chép file mẫu `local.properties.example` thành `local.properties` (file này đã được gitignore) và điền API key:
```properties
MAPS_API_KEY=your_google_maps_api_key
GEMINI_API_KEY=your_gemini_api_key
```
*(Android Studio sẽ tự thêm `sdk.dir` khi mở project.)*

### 4. Cấu hình Firebase (`google-services.json`)
1. Tạo/truy cập project Firebase của nhóm với package name `com.homie.app`.
2. Tải file `google-services.json` và đặt vào thư mục `app/google-services.json` (tham khảo cấu trúc tại `app/google-services.json.example`).
3. Plugin `com.google.gms.google-services` sẽ **tự động kích hoạt** khi phát hiện `app/google-services.json`. *(Dự án vẫn build & chạy UI bình thường trước khi thêm file này.)*

### 5. Build & chạy Unit Tests
```bash
# Windows PowerShell
.\gradlew.bat testDebugUnitTest assembleDebug

# macOS / Linux
./gradlew testDebugUnitTest assembleDebug
```

---

## Phát bản test (Firebase App Distribution)

Workflow `App Distribution` (`.github/workflows/app-distribution.yml`) build **debug APK** và gửi tới nhóm tester `testers` trên Firebase App Distribution.

- **Khi nào chạy:** tự động khi có commit được merge vào `main`, hoặc chạy tay ở tab **Actions → App Distribution → Run workflow**.
- **Secrets bắt buộc** (Settings → Secrets and variables → Actions; chỉ admin của repo mới thêm được):
  - `FIREBASE_SERVICE_ACCOUNT`: nội dung JSON của service account có vai trò *Firebase App Distribution Admin*.
  - `DEBUG_KEYSTORE_BASE64`: kết quả của `base64 -w0 <debug.keystore của nhóm>` để mọi bản build cùng chữ ký (cài đè được lên nhau).
  - Thiếu một trong hai secret, workflow sẽ dừng ngay với thông báo lỗi rõ ràng.
- **Thêm tester:** Firebase console → App Distribution → Testers & Groups → nhóm `testers` → thêm email.
- **Lưu ý:** bản gửi đi là debug APK chạy bằng dữ liệu giả (không có `google-services.json` trong CI). APK cũng được lưu ở mục Artifacts của lần chạy (giữ 14 ngày).

---

## Quy trình làm việc nhóm (Git Workflow)

Xem chi tiết tại [CONTRIBUTING.md](CONTRIBUTING.md):
- `main`: nhánh ổn định để demo/nộp bài (chỉ merge từ `develop`).
- `develop`: nhánh tích hợp chung của cả nhóm.
- Nhánh tính năng: `feature/<module>/<ten-chuc-nang>` (ví dụ `feature/listings/home-feed`, `feature/identity/kyc-ocr`).
- Luôn tạo Pull Request vào `develop` và đảm bảo GitHub Actions CI (`Android CI`) pass trước khi merge.
