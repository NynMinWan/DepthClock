# DepthClock – Đồng hồ chiều sâu cho Android (Samsung One UI)

Live Wallpaper đồng hồ kính mờ (**Liquid Glass / Depth Effect**) chạy thời gian thực ẩn phía sau chủ thể tiền cảnh, kèm **lịch âm Việt Nam** (thuật toán Hồ Ngọc Đức UTC+7) và **tự động cập nhật trong app từ GitHub Releases**.

## Tính năng chính
- **Live Wallpaper** (`WallpaperService`) cập nhật đúng mỗi phút khi hiển thị, tiết kiệm pin AMOLED, không xung đột vân tay / Face Unlock trên Samsung Galaxy A35.
- **Đồng hồ Liquid Glass**: 4 kiểu hiển thị (*Kính mờ*, *Đặc*, *Viền kính*, *Mềm mại*), 4 font (*Cao hẹp*, *Đậm*, *Hiện đại*, *Cổ điển*), kéo thả trực tiếp vị trí trên khung xem trước 19.5:9.
- **3 chế độ tách chủ thể**:
  1. **Tự tách AI (Google ML Kit Subject Segmentation)**
  2. **Tách bầu trời thông minh (Offline)** — tối ưu cho ảnh tòa nhà, phố xá, núi
  3. **Cọ chỉnh tay** (Giữ / Xóa / Hoàn tác / Đảo vùng / Xem vùng đỏ)
- **Ngày dương + Lịch âm Việt Nam** offline (hỗ trợ cả tháng nhuận).
- **Lưu & chuyển nhanh nhiều mẫu (Presets)**.
- **Tự động cập nhật trong app**: kiểm tra GitHub Releases (`NynMinWan/DepthClock`), tải APK có thanh tiến trình %, kiểm tra SHA-256 và mở trình cài đặt Android trực tiếp.

## Cách cài đặt trên Samsung Galaxy A35 (One UI)
1. Tải file `DepthClock-v*.apk` mới nhất trong mục **Releases** và cài đặt.
2. Mở **DepthClock** → chọn ảnh → tách chủ thể → kéo vị trí đồng hồ → bấm **Áp dụng** → chọn **Màn hình khóa** (hoặc Cả hai).
3. Để không bị trùng 2 đồng hồ trên màn hình khóa Samsung: nhấn giữ màn hình khóa → thu nhỏ/kéo gọn đồng hồ mặc định, hoặc dùng **Good Lock → LockStar** để ẩn hẳn.

Từ bản **`v1.1.0`** trở đi, mỗi khi có release mới trên GitHub, app sẽ tự báo cập nhật (hoặc bấm icon mũi tên cập nhật trên thanh trên cùng) và tải/cài đè trực tiếp mà không mất preset đã lưu.

## Phát hành bản cập nhật mới (cho chủ repo)
> Giữ cùng 1 file keystore (`depthclock-release.jks`) và khai báo trong `keystore.properties` (không commit lên GitHub!) để Android cho phép cập nhật đè mượt mà.

1. Tăng `versionCode` và `versionName` trong `app/build.gradle.kts`.
2. Chạy script:
   ```powershell
   .\release.ps1 -Tag v1.1.1 -Notes "Mô tả thay đổi"
   ```
   Script sẽ chạy unit test, build APK release đã ký, và tạo GitHub Release mới kèm file `.apk`!
