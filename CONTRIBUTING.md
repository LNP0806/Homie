# Hướng dẫn đóng góp & Quy ước Git (Group 09 – Homie)

## 1. Chiến lược phân nhánh (Branching)

| Nhánh | Mục đích | Quy tắc |
| :--- | :--- | :--- |
| `main` | Bản ổn định sẵn sàng demo / nộp bài | Chỉ merge từ `develop` sau khi kiểm thử |
| `develop` | Nhánh tích hợp chung cho cả nhóm | Merge qua Pull Request (ít nhất 1 review) |
| `feature/<module>/<task>` | Phát triển màn hình / tính năng mới | Tách từ `develop`, PR ngược về `develop` |
| `fix/<module>/<bug>` | Sửa lỗi | Tách từ `develop`, PR ngược về `develop` |

### Tên `<module>` chuẩn
- `identity` (23120292 – Nguyễn Quốc Lộc)
- `listings` (23120321 – Lâm Nhật Phong)
- `matching` (23120322 – Lê Thanh Phong)
- `coliving` / `admin` (24120463 – Nguyễn Hồ Quang Tiến)
- `core` (thay đổi dùng chung: theme, navigation, models, compatibility)

Ví dụ:
```bash
git checkout develop
git pull origin develop
git checkout -b feature/listings/create-listing-wizard
```

---

## 2. Quy ước Commit (Conventional Commits)

```text
<type>(<scope>): <mô tả ngắn gọn>
```

Các `<type>` hay dùng:
- `feat`: thêm tính năng / màn hình mới (vd: `feat(identity): implement lifestyle quiz wizard`)
- `fix`: sửa lỗi (vd: `fix(matching): prevent duplicate swipe documents`)
- `refactor`: tái cấu trúc code không đổi hành vi
- `docs`: cập nhật tài liệu
- `test`: thêm hoặc sửa unit/UI test
- `chore`: cấu hình Gradle, CI, dependencies

---

## 3. Tổ chức code trong mỗi Feature Package

Mỗi thành viên nên tách từng màn hình lớn ra thư mục con bên trong module của mình để dễ bảo trì và tránh conflict:

```text
feature/<module>/
├── data/          # Repository interface & Firestore implementation
├── ui/
│   ├── <screen>/  # <Screen>Screen.kt, <Screen>ViewModel.kt, <Screen>UiState.kt
│   └── components/
```

Quy ước kiến trúc chi tiết (Repository → ViewModel → UiState → Screen, nguồn dữ liệu fake/Firestore, cách test): xem [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## 4. Checklist trước khi mở Pull Request

- [ ] Code chỉ chỉnh sửa trong phạm vi module được giao (nếu cần sửa `core/` hoặc `navigation/`, hãy thông báo nhóm trước).
- [ ] Không commit `local.properties`, `app/google-services.json`, API key hoặc file build.
- [ ] Đã chạy `.\gradlew.bat testDebugUnitTest assembleDebug` thành công trên máy local.
- [ ] Giao diện hiển thị tốt ở cả Light mode và Dark mode.
