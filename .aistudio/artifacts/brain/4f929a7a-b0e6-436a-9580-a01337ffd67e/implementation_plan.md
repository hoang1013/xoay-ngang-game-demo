# Kế Hoạch Chuyển Đổi Toàn Bộ Game "Cây Tri Thức" Sang Màn Hình Ngang Cố Định (Landscape)

Kế hoạch này mô tả chi tiết phương án chuyển đổi giao diện, bố cục HUD và hình học không gian sang hướng **ngang cố định (`sensorLandscape`)**, đồng thời bảo toàn **100% logic gameplay, thuật toán học tập, âm thanh và dữ liệu `creatures.json`** hiện có.

---

## Các Quyết Định Đã Chốt Với Bạn

1. **Tỷ lệ Cây Tri Thức:** Giữ tán cây lớn chạm sát mép trên phía sau thanh HUD ngang để tạo cảm giác hùng vĩ, đồng thời mở rộng bãi cỏ hai bên trái/phải.
2. **Vị trí nút Thuần hóa thú (cấp 7+):** Chuyển từ cạnh giữa-phải xuống hàng **góc dưới-trái**, đặt gọn cạnh nút **Lắc cây**.
3. **Phạm vi màn chơi phụ:** Tự động điều chỉnh vùng an toàn ngang và phối cảnh cho **toàn bộ màn chơi** (Cây Tri Thức, Suối Nguồn, Đại Lộ, Bầu Trời và Ngọn Đồi) tương thích cả màn hình **16:9** lẫn **20:9** siêu rộng.

---

## 1. Khóa Hướng Ngang & Chế Độ Toàn Màn Hình Tràn Viền

* **Khóa hướng xoay:** Cập nhật Activity chính trong `AndroidManifest.xml` từ `portrait` sang `sensorLandscape` (cho phép xoay ngang cả 2 chiều thuận tay trẻ nhỏ, loại bỏ hoàn toàn chế độ dọc).
* **Toàn màn hình (Immersive Transient Bars):** Cấu hình `WindowInsetsControllerCompat` trong `MainActivity` ẩn thanh trạng thái và thanh điều hướng hệ thống theo kiểu `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE` (vuốt cạnh mới hiện tạm, tự động áp dụng lại khi lấy lại focus). Bật chế độ vẽ tràn qua vùng camera đục lỗ (`LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`).
* **Tách biệt lớp nền và lớp HUD:**
  * **Lớp nền Canvas (4 lớp rừng Parallax, bầu trời, bãi cỏ, dòng suối, đại lộ):** Vẽ tràn viền 100% full-screen không bị cắt viền đen.
  * **Lớp HUD & Modal:** Áp dụng `safeDrawingPadding()` / `displayCutoutPadding()` riêng cho lớp điều khiển để cụm nút ở 4 góc không bao giờ bị camera đục lỗ hay tai thỏ che khuất ở cả hai chiều ngang.

---

## 2. Tối Ưu Bố Cục HUD Cho Màn Hình Ngang (~360dp – 410dp chiều cao)

Sắp xếp lại HUD theo nguyên tắc **chừa trống toàn bộ vùng giữa màn hình** để bé quan sát và tương tác thoải mái bằng 2 tay (mọi vùng chạm tối thiểu `48dp × 48dp`):

```
+------------------------------------------------------------------------------+
| [Avatar][Giờ][Thời tiết]     [ Thanh Nhiệm Vụ / Bảng Điểm gọn ]   [Lv][La bàn]|
| [Sổ Tay]                                                                     |
|                                                                              |
|                       VÙNG CHƠI CHÍNH (CÂY / SUỐI / ĐẠI LỘ / BẦU TRỜI)       |
|                        (Tán Cây Tri Thức lớn vươn lên sau lớp HUD trên)      |
|                                                                              |
| [Lắc cây] [Thuần hóa]                                            [Rương gỗ]  |
+------------------------------------------------------------------------------+
```

* **Góc trên-trái:**
  * Hàng 1: `Profile Avatar` (42–44dp) + đồng hồ thời gian + biểu tượng thời tiết.
  * Ngay dưới Avatar: nút **Sổ Tay Sinh Vật** (48–50dp) giữ **cùng một tọa độ cố định** từ màn Sảnh chờ (`SPLASH_PLAY`) sang mọi màn chơi.
* **Giữa-trên:** Rút gọn chiều cao thanh nhiệm vụ, bảng bài học (Đại Lộ) và bảng tỷ số (Đấu tay đôi / Thử thách) lên sát mép trên an toàn (thay vì đẩy sâu xuống `52–56dp` như bản dọc) để không đè vào vùng chơi.
* **Góc trên-phải:** Nhóm cụm **Chọn Level nhanh (+ thanh XP/wave)** đặt ngang hàng gọn gàng bên cạnh nút **La bàn chuyển cảnh**, tránh chồng chéo và cách an toàn với camera cạnh phải.
* **Góc dưới-trái:** Hàng ngang chứa nút **Lắc cây** (48dp) đặt cạnh nút **Thuần hóa thú** (48dp+, xuất hiện từ cấp 7). Bảng mở rộng thuần hóa (`AnimalTamingMiniPanel`) được thu gọn chiều cao để hiển thị gọn trên màn ngang mà không bị tràn dọc.
* **Góc dưới-phải:** **Rương kho báu gỗ** giữ gọn góc dưới-phải với tỷ lệ cân đối cho màn ngang.

---

## 3. Điều Chỉnh Thế Giới Game & Toàn Bộ Màn Chơi Phụ (16:9 & 20:9)

* **Tọa độ tương đối an toàn (`0f..1f`):**
  * Chuẩn hóa biên ngang an toàn (`~0.06f..0.94f`) cho mọi thực thể (ếch, sóc, rùa, chim, đá, thẻ câu hỏi, vật phẩm) để không bị cắt sát mép hay khuất sau camera trên màn siêu rộng `20:9`.
  * Kiểm tra và hiệu chỉnh hệ số tỷ lệ thực thể (`EntityWorldScaleConfig`) khi chiều cao màn hình ngang nhỏ hơn chiều cao màn dọc, đảm bảo sinh vật, bóng đổ và thẻ số vẫn rõ nét, dễ chạm (`>= 48dp`) mà không bị thu nhỏ quá mức.
* **Khu trung tâm – Cây Tri Thức:**
  * Giữ đường chân cỏ và tỷ lệ tán cây lớn vươn sát mép trên phía sau thanh HUD; mở rộng vùng chạy nhảy của thú và bóng cây sang hai bãi cỏ rộng bên trái và bên phải.
* **Màn Suối Nguồn Tri Thức (`STREAM_OF_KNOWLEDGE`):**
  * Thiết kế lại đường tâm dòng suối uốn chéo mềm mại từ **đường chân trời góc trên-phải** (`centerX ≈ 0.66f`) chảy xuống **góc dưới-trái/giữa** (`centerX ≈ 0.40f..0.44f`), thu gọn bề rộng tương đối theo chiều ngang để tạo chiều sâu phối cảnh dài hơn và giữ **hai bờ cỏ trái – phải thật rộng rãi** cho ếch nhảy, bèo sen và tảng đá.
* **Các màn chơi phụ khác:**
  * **Đại Lộ Tri Thức (`BOULEVARD_OF_KNOWLEDGE`):** Điều chỉnh độ mở mặt đường và làn xe theo tỷ lệ ngang `16:9` / `20:9` để đường không bị bè quá rộng, bảng nhiệm vụ nằm gọn ở mép trên-giữa.
  * **Bầu Trời Tri Thức (`SKY_OF_KNOWLEDGE`):** Mở rộng không gian bay ngang cho đại bàng và sinh vật mồi, căn chỉnh vùng hạ cánh an toàn tránh HUD trên/dưới.
  * **Ngọn Đồi Tri Thức (`HILL_OF_KNOWLEDGE`):** Cân đối tỷ lệ đồi cỏ và cụm thực thể tương tác theo khung ngang rộng.

---

## 4. Tương Thích Modal Sổ Tay Sinh Vật (Tỷ Lệ 264:172)

* **Công thức kích thước tối ưu màn ngang:** Cập nhật bộ tính kích thước đáp ứng trong `PageFlipPhysics.computeResponsiveBookSize` và `CreatureJournalOverlay` theo chuẩn:
  `bookWidth = min(maxWidth * 0.86f, maxHeight * 0.84f * 264f / 172f)`
  (cộng thêm phần bù viền khung sách và thanh tiêu đề gọn 1 dòng) để cuốn sách mở 2 trang **lớn, rõ chữ, không tràn dọc** trên cả máy màn hình ngang nhỏ (~360dp chiều cao) lẫn màn hình `20:9`.
* **Bảo toàn 100% tính năng đã làm:** Giữ nguyên hoàn toàn cấu trúc dữ liệu `creatures.json`, hiệu ứng lật 6 dải vật lý 3D, tiếng sột soạt, nút Loa phát âm không xung đột cử chỉ và trạng thái bóng tối "Chưa khám phá".
* **Vùng an toàn camera:** Modal Sổ tay và các hộp thoại phụ dùng `safeDrawingPadding()` để nút Đóng `(X)` ở góc trên-phải luôn dễ bấm.

---

## 5. Rà Soát Các Nhóm Thành Phần Ảnh Hưởng & Kế Hoạch Kiểm Thử

### Nhóm thành phần cần cập nhật (không chạm vào logic gameplay & `creatures.json`)
1. **Cấu hình hướng & cửa sổ toàn màn hình:** `AndroidManifest.xml`, `MainActivity.kt`.
2. **Bố cục HUD ngang, Sảnh chờ & Bảng Thuần hóa:** `WorldHudOverlay.kt`, `KnowledgeWorldScreen.kt`, `AnimalTamingMiniPanel.kt`, `SatelliteSceneOverlays.kt`, `CentralMeadowSpecialOverlays.kt`.
3. **Hình học không gian, Tỷ lệ thực thể & Vẽ cảnh 16:9 / 20:9:** `SatelliteSceneEngines.kt` (hình học Suối Nguồn chéo & Đại Lộ), `EnvironmentCanvas.kt`, `EntityWorldScaleConfig.kt`, `EagleHunterEngine.kt`, `EagleWorldAndMinigameLayer.kt`, `MeadowLanePlacer.kt` / `FrogMotionEngine.kt`.
4. **Khung hiển thị Sổ Tay Sinh Vật màn ngang:** `PageFlipPhysics.kt`, `CreatureJournalOverlay.kt`.

### Kế hoạch xác minh sau khi triển khai
* **Biên dịch toàn dự án:** Chạy `compile_applet` xác nhận không phát sinh lỗi cú pháp, tài nguyên hay layout Compose.
* **Kiểm thử đơn vị (`gradle :app:testDebugUnitTest`):**
  * Kiểm thử hình học dòng suối chéo mới: tâm suối đi từ góc trên-phải (`> 0.58f`) xuống góc dưới-trái/giữa (`< 0.48f`), hai bờ cỏ trái và phải đều còn khoảng rộng an toàn, tọa độ đá và bèo nằm gọn trong `[0.05f..0.95f]`.
  * Kiểm thử công thức kích thước Sổ Tay Sinh Vật `min(maxWidth * 0.86f, maxHeight * 0.84f * 264f / 172f)` trên các cấu hình màn ngang tiêu chuẩn **16:9** (vd: `640×360dp`, `731×411dp`) và **20:9** (vd: `800×360dp`, `915×412dp`) đảm bảo đúng tỷ lệ `264:172` và không tràn biên dọc/ngang.
  * Đảm bảo toàn bộ bộ test hiện có (vật lý lật trang, bộ nạp `creatures.json`, trạng thái `unlocked`, quỹ đạo thực thể) tiếp tục vượt qua 100%.
