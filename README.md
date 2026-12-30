# Âm Lịch (Minimalist Black & White APK)

Ứng dụng Android xem ngày **dương lịch – âm lịch Việt Nam (`UTC+7`)** tối giản, siêu nhẹ cho máy yếu:
không dùng AndroidX, không Compose, không Kotlin stdlib, không thư viện mạng — chỉ Android SDK thuần + SQLite + RemoteViews.

## Tính năng chính
- **Lịch Dương – Âm chuẩn Việt Nam (1900–2100):** Thuật toán Hồ Ngọc Đức (`UTC+7`), hỗ trợ tháng nhuận, Tết, Giao thừa.
- **Thông tin lịch truyền thống:** Can Chi (năm / tháng / ngày / giờ Tý), Tiết khí (24 tiết), 6 Giờ hoàng đạo, đánh dấu **Mùng 1** và **Rằm**.
- **Giao diện trắng – đen tối giản (Sáng / Tối):** Chế độ tối dùng **đen thuần `#000000`** (mọi màu đều trung tính `R == G == B`, tuyệt đối không ngả xanh), tối ưu pin và màn hình AMOLED.
- **Widget màn hình chính (`Âm Lịch Hôm Nay`):** Hiển thị ngày dương, thứ, ngày âm, Can Chi, badge Mùng 1 / Rằm và việc cần làm hôm nay; tự đồng bộ theme sáng/tối và tự nhảy ngày qua `00:00`.
- **Ghi chú / To-do theo ngày & nhắc thông báo:** Lưu cục bộ bằng `SQLite`, có chấm báo ngày có ghi chú trên lịch, tick hoàn thành/xóa, chọn giờ nhắc (mặc định `07:00`) và tự khôi phục lịch nhắc sau khi khởi động lại máy.
- **Tự cập nhật trong app qua GitHub Releases:** Tự kiểm tra `https://github.com/lehuubang146/lunar-schedule-rust/releases/latest` (mỗi 24h hoặc bấm dòng phiên bản cuối màn hình). Khi có bản mới sẽ hiện banner + hộp thoại trong app, tải thẳng APK qua HTTPS và mở trình cài đặt cập nhật đè (giữ nguyên toàn bộ ghi chú).
- **Chạm vuốt mượt trên máy yếu:** Lưới lịch 6×7 tái sử dụng cố định 42 ô `View` (không cấp phát mới khi chuyển tháng/chọn ngày), hỗ trợ vuốt ngang trên lưới lịch để đổi tháng.

## File APK đã build
- `dist/am-lich-v1.0.0.apk` (đã căn chỉnh `zipalign` và ký số v1/v2/v3).
- `minSdk`: 24 (Android 7.0+) · `targetSdk`: 36.

## Cài đặt lần đầu
Tải file `am-lich-v*.apk` từ trang [Releases](https://github.com/lehuubang146/lunar-schedule-rust/releases) hoặc cài qua ADB:
```powershell
adb install -r dist\am-lich-v1.0.0.apk
```
Sau khi cài, nhấn giữ màn hình chính → **Tiện ích (Widgets)** → chọn **Âm Lịch Hôm Nay**.

## Phát hành bản cập nhật mới (không cần gửi file APK tay)
1. Tăng `android:versionCode` và `android:versionName` trong `AndroidManifest.xml` (ví dụ `2` / `1.0.1`).
2. Commit & đẩy tag mới:
   ```powershell
   git add -A
   git commit -m "Release v1.0.1"
   git tag v1.0.1
   git push origin main --tags
   ```
3. GitHub Actions (`.github/workflows/release.yml`) sẽ tự chạy unit test, build APK, ký số và tạo Release. Mọi máy đang cài app sẽ tự hiện thông báo **Có bản cập nhật mới v1.0.1** ngay trong app.

> **Quan trọng để cập nhật đè không mất ghi chú:** Hãy thêm 4 Repository Secrets trên GitHub (`Settings → Secrets and variables → Actions`) từ file `build/debug.keystore` cục bộ của bạn (KHÔNG commit file keystore lên git):
> - `KEYSTORE_BASE64`: nội dung base64 của `build/debug.keystore`
> - `KEYSTORE_PASSWORD`: `android`
> - `KEY_ALIAS`: `amlichdebug`
> - `KEY_PASSWORD`: `android`

## Tự build lại & chạy unit test
```powershell
# Chạy unit test cho lõi lịch âm, bảng màu #000000/#FFFFFF, validation ghi chú và update checker
javac -encoding UTF-8 -d build\test-classes src\com\amlich\core\*.java tests\*.java
java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp build\test-classes LunarCalendarTest
java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" "-Dstderr.encoding=UTF-8" -cp build\test-classes UpdateLogicTest

# Build & ký APK mới
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

## Port phần lõi sang Rust với `rust-anything` (tùy chọn)
Thư mục lõi `src/com/amlich/core/` được viết thuần `public static` (không phụ thuộc Android SDK, không đọc clock/locale/biến toàn cục). Đã kiểm tra bằng:
```powershell
rust-anything analyze src\com\amlich\core --lang java --json
```
Kết quả: `parse_errors: 0`, `blocked: 0`, `LunarCalendar.java` (`20/22` exports bridgeable qua JNI) và `NoteValidation.java` (`4/4` exports bridgeable) đều ở trạng thái `ready`.

> Lưu ý: Hiện máy chưa cài `rustc`/`cargo`. Nếu sau này muốn thử port phần lõi sang Rust `.so` (sẽ làm APK lớn hơn vài trăm KB do thêm thư viện native mỗi ABI), chỉ cần chạy:
> ```powershell
> winget install Rustlang.Rustup
> rustup target add aarch64-linux-android armv7-linux-androideabi
> ```
> rồi tiếp tục với `rust-anything bridge` / `record` / `diff` / `gate`.
