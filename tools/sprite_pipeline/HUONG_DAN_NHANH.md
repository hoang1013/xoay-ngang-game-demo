# Hướng Dẫn Nhanh — Pipeline Spritesheet 2D Offline (Cây Tri Thức)

Hệ thống chạy **100% offline trên PC (0 token)**, dùng chung môi trường ảo Python tại `tools/sprite_pipeline/.venv`.

---

## 1. Khởi chạy 1-Click (ngoài thư mục gốc dự án)

- **`CHAY_TAT_CA.bat`**: Mở đồng thời cả **Mini-App Bước 1** (và tự mở trình duyệt) lẫn **Trình tự động xử lý Google Drive**.
- **`MO_APP_BUOC_1.bat`**: Chỉ mở Mini-App Bước 1 (`http://127.0.0.1:8765`).
- **`BAT_TU_DONG_XU_LY.bat`**: Chỉ bật trình chạy nền `drive_watcher.py` canh thư mục Google Drive.

### Tạo Shortcut ra Desktop (Windows)
1. Chuột phải vào file **`CHAY_TAT_CA.bat`** → chọn **Show more options** (Win 11) → **Send to** → **Desktop (create shortcut)**.
2. Đổi tên shortcut ngoài Desktop thành **Cây Tri Thức - Tạo Sprite**. Từ nay chỉ cần click đúp là chạy ngay.

---

## 2. Quy trình tạo nhân vật mới hằng ngày

1. **Chuẩn bị ảnh 16:9 (Mini-App Bước 1):**
   - **Tab 1:** Kéo-thả ảnh Bing AI → kiểm tra khung cắt & đặt tên `<tenCon>_<tuThe>` (vd: `frog_hop`, `spider_hop`) → **Lưu vào Kho Tư Thế** (`00_Pose_Library/`).
   - **Tab 2:** Chọn chế độ `1slot` / `2slot` / `3slot`, gán ảnh vào ô, căn thẳng hàng trên nền xám `#808080`, chọn hành động → **Xuất ảnh 16:9 & Copy Prompt** (`00_Flow_Inputs/`).
2. **Tạo video trên Google Flow:** Tải ảnh trong `00_Flow_Inputs/` và dán prompt vừa copy lên Google Flow để lấy video `.mp4`.
3. **Thả video vào Google Drive (`01_Input_Videos/`):**
   - Đặt tên video theo chuẩn `<N>slot__<ten1>_<ten2>...__<hanhDong>.mp4` (vd: `2slot__frog_spider__hop.mp4`).
   - `drive_watcher.py` tự chờ file sync xong (>= 3 giây không đổi kích thước), cắt cột, tách nền `isnet-anime`, co viền chống lem, xuất spritesheet vào `_staging_data/` và tạo GIF nền cỏ xanh có đánh số `#1, #2...` trong **`04_Cho_Duyet/`**. Video gốc được chuyển vào `01_Input_Videos/_processed/`.
4. **Duyệt trên điện thoại (hoặc PC):**
   - Mở GIF trong **`04_Cho_Duyet/`** để xem thử.
   - Nếu có frame lỗi (vd frame `#4` và `#9`), đổi tên thành `frog_hop__drop_4_9.gif`.
   - Di chuyển GIF vào **`05_Da_Duyet/`** → hệ thống tự bỏ frame lỗi, nén tối ưu PNG đưa vào `app/src/main/assets/animals/<tenCon>/<tuThe>.png`, tự cập nhật `animals_manifest.json`, và chuyển GIF sang **`07_Da_Nhap_Game/`**.

---

## 3. Tự chỉnh kích thước Frame, FPS, Đường dẫn (`config.json`)

File cấu hình nằm tại: **`tools/sprite_pipeline/config.json`**

Mở bằng Notepad hoặc VS Code và sửa trực tiếp các thông số trong khối `"video_pipeline"` và `"paths"`:

| Khóa trong `config.json` | Giá trị mặc định | Ý nghĩa & gợi ý chỉnh sửa |
| --- | --- | --- |
| `video_pipeline.target_frame_size` | `160` | Kích thước 1 frame vuông (px). Đổi thành `128` nếu muốn APK siêu nhẹ, hoặc `192` / `256` nếu cần con vật lớn nét hơn. |
| `video_pipeline.extract_fps` | `10` | Số frame tách ra mỗi giây từ video và tốc độ lặp mặc định trong game (`fps`). Tăng lên `12`–`15` nếu muốn mượt hơn. |
| `video_pipeline.max_frames` | `12` | Số frame tối đa giữ lại cho 1 animation (giảm RAM & dung lượng APK). |
| `video_pipeline.erode_alpha_px` | `1` | Độ co viền (px) để gọt viền xám nén video. Đặt `0` nếu viền mảnh quá bị mất nét, `2` nếu vẫn còn viền xám. |
| `video_pipeline.alpha_threshold` | `110` | Ngưỡng lọc pixel mờ (`0..255`). Tăng lên `130` nếu viền còn mờ; hạ xuống `80` nếu chi tiết mảnh bị khuyết. |
| `video_pipeline.png_quantize_rgba` | `true` | Tự động nén bảng màu RGBA 256 màu nếu nhẹ hơn lossless mà vẫn giữ trong suốt. |
| `paths.drive_sync_dir` | `G:\My Drive\CayTriThuc_DriveSync` | Thư mục Google Drive đồng bộ trên PC. |
| `paths.game_assets_dir` | `../../app/src/main/assets/animals` | Thư mục nhận spritesheet `.png` trong project Android. |
| `paths.manifest_path` | `../../app/src/main/assets/animals/animals_manifest.json` | Đường dẫn tới file `animals_manifest.json` của game. |

---

## 4. Theo dõi Log & Xử lý lỗi

- **Nhật ký hoạt động:** Xem tại `tools/sprite_pipeline/pipeline.log`.
- **Video/GIF bị lỗi:** Tự động chuyển sang thư mục **`06_Can_Sua_Hoac_Bo/`** kèm file `<ten>_error.txt` ghi rõ nguyên nhân.
- **Chạy tự kiểm thử khép kín (Dry Run):**
  ```powershell
  tools\sprite_pipeline\.venv\Scripts\python.exe tools\sprite_pipeline\test_pipeline_smoke.py
  ```
