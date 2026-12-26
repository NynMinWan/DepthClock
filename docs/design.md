# DepthClock — Thiết kế ứng dụng Live Wallpaper đồng hồ chiều sâu

## Mục tiêu & Ý định
Xây dựng ứng dụng Android `.apk` gọn nhẹ, chạy hoàn toàn cục bộ trên **Samsung Galaxy A35** (1080×2340, 19.5:9, One UI) để tạo **hình nền chiều sâu (Depth Effect)** tương tự ảnh mẫu:
- **Đồng hồ kiểu kính mờ cao/dài** hiển thị thời gian thực, nằm **ẩn phía sau chủ thể tiền cảnh** (tòa nhà, người, núi, vật thể...).
- **Ngày dương + Lịch âm Việt Nam** (ví dụ: `Th 3, 24 thg 3 · 6/2 năm Bính Ngọ`) tính offline chuẩn theo múi giờ Việt Nam (`Asia/Ho_Chi_Minh`, UTC+7).
- **Không** giả lập màn hình khóa (bỏ nút Đèn pin/Camera/vuốt mở khóa) để đảm bảo mượt, tiết kiệm pin AMOLED và không xung đột vân tay/Face Unlock trên One UI.

## Ràng buộc & Phi mục tiêu
- Chạy 100% trên thiết bị, không đăng nhập, không quảng cáo, không gửi ảnh người dùng ra ngoài.
- Không thể chèn đồng hồ mặc định của Samsung ra sau vật thể (giới hạn hệ điều hành không root) → dùng `WallpaperService` (Live Wallpaper) kèm hướng dẫn ẩn đồng hồ mặc định One UI / LockStar.
- Hỗ trợ `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36` (tương thích hoàn toàn Galaxy A35 Android 14/15/16).

## Các phương án đã cân nhắc
1. **Cách 1 (Đã chọn): AI ML Kit Subject Segmentation + Tách bầu trời thông minh (offline) + Cọ chỉnh tay.**
   - Tiện nhất vì vừa tách người/vật thể cực nhanh bằng ML Kit, vừa xử lý tốt ảnh kiến trúc/tòa nhà có trời sáng ở trên bằng chế độ Tách trời offline, lại có cọ tô/tẩy chỉnh viền sắc nét khi cần.
   - Đánh đổi: ML Kit tải model qua Play Services lần đầu dùng (nếu offline vẫn dùng ngay chế độ Tách trời & cọ tay).
2. **Cách 2: Chỉ tách bầu trời offline + cọ chỉnh tay.** Nhẹ nhất nhưng kém tiện với ảnh chân dung/trong nhà.
3. **Cách 3: Chỉ cọ tô tay.** Quá tốn công mỗi lần đổi ảnh.

## Kiến trúc kỹ thuật (do builder quyết định)
- **Ngôn ngữ / UI**: Kotlin + Jetpack Compose + Material 3 (giao diện tối tinh gọn, xem trước trực tiếp tỉ lệ màn hình khóa).
- **Phân tách lớp ảnh (Depth Layer Pipeline)**:
  - Lưu cục bộ trong `filesDir`: `bg.jpg` (ảnh nền đã crop tỉ lệ màn hình) + `fg_mask.png` (mask alpha 8-bit độ phân giải phù hợp màn hình).
  - 3 chế độ tạo/chỉnh mask:
    1. **Tự động AI**: Google ML Kit Subject Segmentation (`play-services-mlkit-subject-segmentation`), tự rơi về thông báo thân thiện nếu chưa tải model/offline.
    2. **Tách bầu trời**: Flood-fill/ngưỡng thông minh từ cạnh trên xuống dựa trên độ sáng, độ bão hòa và chênh lệch màu sắc (kèm thanh kéo Độ nhạy + Độ mềm viền feather). Cực hợp ảnh tòa nhà/đường phố/núi.
    3. **Cọ tay**: Tô Giữ (hiện chủ thể che đồng hồ) / Xóa (làm lộ đồng hồ), chỉnh kích cỡ cọ + Hoàn tác + Xóa sạch/Đảo vùng.
- **Bộ vẽ dùng chung (`DepthClockRenderer`)**:
  - Dùng chung 1 renderer `Canvas` cho cả màn hình **Xem trước (Editor)** lẫn **`DepthWallpaperService`** (Live Wallpaper), đảm bảo kết quả trên màn khóa khớp 100% lúc chỉnh sửa.
  - **Hiệu ứng đồng hồ kính mờ (Liquid Glass)**:
    - Font số cao/hẹp hiện đại, hỗ trợ kéo dài chiều dọc (`scaleY`), đổi cỡ chữ, độ giãn ký tự, kéo vị trí X/Y trực tiếp bằng ngón tay trên preview.
    - Render nhiều lớp: bóng đổ mềm + thân kính mờ (gradient trắng bán trong suốt / hiệu ứng lấy sáng nền sau) + viền sáng highlight (`Stroke` + `LinearGradient`).
    - Tùy chọn 4 kiểu hiển thị: *Kính mờ (Liquid Glass)*, *Trắng đặc*, *Viền kính*, *Tối giản*.
    - Tùy chọn màu sắc, độ mờ/trong suốt, định dạng 24h/12h, bật/tắt ngày dương + lịch âm Việt Nam + cỡ chữ ngày.
- **Lịch âm Việt Nam (`VietnameseLunarCalendar`)**:
  - Cài đặt thuật toán thiên văn Hồ Ngọc Đức (chuẩn UTC+7) thuần Kotlin, 0 dependency, xuất định dạng `Th 3, 24 thg 3 · 6/2 năm Bính Ngọ` (hỗ trợ cả tháng nhuận).
- **Live Wallpaper (`DepthWallpaperService`)**:
  - Cập nhật mỗi phút qua `Handler` (tiết kiệm tối đa pin, dừng hoàn toàn khi `onVisibilityChanged(false)`).
  - Bắt `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`, `ACTION_DATE_CHANGED` để đồng bộ ngay khi đổi giờ/qua ngày.
  - Tự đọc lại cấu hình & ảnh khi người dùng bấm **Lưu & Đặt hình nền** mà không cần khởi động lại máy.
- **Lưu trữ & Đặt hình nền**:
  - `SharedPreferences` + JSON/file trong `filesDir` (hỗ trợ lưu và chuyển nhanh nhiều preset đã tạo).
  - Nút **Áp dụng hình nền** mở trực tiếp `WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER` trỏ vào `DepthWallpaperService` (có fallback `ACTION_LIVE_WALLPAPER_CHOOSER` nếu thiết bị chặn).
  - Kèm hộp hướng dẫn ngắn 3 bước cho Samsung One UI (chọn *Màn hình khóa* + cách ẩn đồng hồ mặc định bằng Cài đặt / Good Lock LockStar).
- **Quyền**: tối thiểu, dùng `ActivityResultContracts.PickVisualMedia()` (Photo Picker hệ thống Android 13+ không cần xin quyền đọc toàn bộ bộ nhớ!). Không xin quyền vị trí, danh bạ, SMS hay lưu trữ thừa.

## Kịch bản kiểm thử / Xác minh
1. Biên dịch APK thành công bằng Gradle (`assembleDebug`), không lỗi Kotlin/Compose/manifest.
2. Kiểm tra unit test cho `VietnameseLunarCalendar` (đối chiếu các mốc ngày dương ↔ âm nổi tiếng như Tết 2024, Tết 2025, Tết 2026 và ngày `24/03/2026` → `6/2 năm Bính Ngọ` đúng như ảnh mẫu!).
3. Kiểm tra unit test cho `SkyMaskGenerator` (ảnh giả lập trời sáng trên + 2 tòa nhà tối hai bên → mask che đúng 2 tòa nhà và lộ bầu trời!).
4. Xác minh cấu trúc APK (`DepthWallpaperService`, `wallpaper.xml`, permissions tối thiểu, kích thước hợp lý).
