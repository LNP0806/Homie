# Kiến trúc ứng dụng Homie

Tài liệu mô tả quy ước chung mà cả 4 module (Identity, Listings, Matching, Co-living) cùng tuân theo. Tổ chức thư mục xem [CONTRIBUTING.md](../CONTRIBUTING.md) mục 3; cấu trúc dữ liệu xem [FIRESTORE_SCHEMA.md](FIRESTORE_SCHEMA.md).

## 1. Các tầng

```text
UI (Compose)  ->  ViewModel  ->  Repository (interface)  ->  Fake / Firestore implementation
```

| Tầng | Vị trí | Trách nhiệm |
| :--- | :--- | :--- |
| Dùng chung | `core/` | Model, theme, `SessionRepository`, `DataSourceMode`, helper Firestore, `FakeDataset`, `ScreenStates` |
| Data | `feature/<module>/data/` | Interface repository + các implementation (fake, Firestore) |
| DI | `feature/<module>/di/` | Hilt module chọn implementation cho từng interface |
| UI | `feature/<module>/ui/<screen>/` | `<Screen>Screen.kt`, `<Screen>ViewModel.kt`, `<Screen>UiState.kt` |

## 2. Mẫu UiState / ViewModel / Screen

- Repository trả `Flow<...>` cho dữ liệu quan sát liên tục và `AppResult<...>` cho lệnh một lần (ghi, xoá). Dùng `firestoreCall { ... }` để bọc lệnh Firestore thành `AppResult`.
- ViewModel (`@HiltViewModel`) expose đúng một `StateFlow<XUiState>` (`stateIn(WhileSubscribed(5_000))` hoặc `MutableStateFlow` private) và các hàm public cho hành động của người dùng.
- Thông báo một lần (ví dụ lỗi gửi tin) nằm trong UiState: `userMessage: String?` kèm hàm `onMessageShown()`; không dùng kênh riêng.
- Màn hình gồm hai composable:
  - Entry `XScreen(...)`: giữ nguyên tên và tham số hiện tại, lấy ViewModel bằng `hiltViewModel()`, đọc state bằng `collectAsStateWithLifecycle()`.
  - Content `XContent(state, actions...)`: stateless, có `@Preview` (sáng và tối).
- Tham số route (ví dụ `conversationId`) đọc trong ViewModel qua `SavedStateHandle`, nên `HomieNavHost` không phải đổi.
- Trạng thái loading / lỗi (có nút thử lại) / rỗng dùng `LoadingState`, `ErrorState`, `EmptyState` trong `core/ui/components/ScreenStates.kt`.

## 3. Người dùng hiện tại

Inject `SessionRepository` (`core/data/session/`):

- `state: StateFlow<SessionState>` (`SignedOut` hoặc `SignedIn(uid)`), `currentUserIdOrNull()`, `signOut()`.
- Có `google-services.json`: `FirebaseSessionRepository` theo dõi Firebase Auth. Không có: `DemoSessionRepository` luôn đăng nhập với `demo_me`; riêng bản debug dùng `DemoSessionRepository(mockLogin = true)`: mở app ở màn "Đăng nhập (Demo)", có `signInAsDemo()` và đăng xuất ở tab Hồ sơ (tạm thời, đến khi Identity có đăng nhập thật).
- `SessionModule` chọn implementation dựa trên `FirebaseAuth?` có null hay không.

## 4. Nguồn dữ liệu fake / Firestore

- `DataSourceMode` (`FIREBASE` hoặc `FAKE`) được Hilt cung cấp một lần, theo `isFirebaseConfigured(context)` (cùng quy tắc với `AppModule`).
- Hilt module của mỗi feature bind interface repository sang implementation tương ứng, dựa trên `DataSourceMode`. Nếu module mới chỉ có bản fake thì bind thẳng bản fake và ghi chú `shortcut:` trong code.
- Helper Firestore trong `core/data/FirestoreExt.kt`: `Query.asFlow<T>()` và `DocumentReference.asFlow<T>()` cho dữ liệu realtime (gỡ listener khi ngừng quan sát), `firestoreCall { }` cho lệnh một lần.
- Provider `FirebaseAuth?`, `FirebaseFirestore?`, `FirebaseStorage?` trả `null` khi chưa cấu hình Firebase; không gọi trực tiếp trong ViewModel, hãy đi qua repository.

## 5. Dữ liệu fake

`core/data/fake/FakeDataset.kt` có khoảng 8 người dùng demo kèm `LifestyleProfile`, và `DEMO_USER_ID = "demo_me"`. Repository fake của module dựng từ bộ này, lưu trong bộ nhớ (`MutableStateFlow`), nên thao tác thấy được giữa các màn hình trong một lần chạy app và mất khi tắt app.

## 6. Quy tắc test

- Unit test (`app/src/test/`) nhắm vào repository fake và logic thuần; dùng JUnit4 và `runBlocking` với `Flow.first()`.
- Mỗi logic có nhánh (luật mutual like, giới hạn số thành viên, tính điểm) có ít nhất một test.
- Lệnh kiểm tra trước khi mở PR: `./gradlew testDebugUnitTest assembleDebug` (chạy từ thư mục `Homie/`).
