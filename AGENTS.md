# AGENTS.md — Quy Tắc Bất Biến Dự Án Cây Tri Thức

Tài liệu này quy định các bất biến kỹ thuật và kiến trúc bắt buộc cho mọi agent và lập trình viên làm việc trên repository này. Mọi thay đổi mã nguồn phải tuân thủ tuyệt đối các quy tắc bên dưới.

---

## 1. Giữ màn hình ngang (Landscape-Only & Edge-to-Edge)

- Giữ nguyên cấu hình khóa màn hình ngang trong `app/src/main/AndroidManifest.xml` cho `MainActivity`:
  - `android:screenOrientation="sensorLandscape"`
  - `android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"`
- Bảo toàn thiết lập toàn màn hình trong `app/src/main/java/com/example/MainActivity.kt`: `enableEdgeToEdge()`, ẩn thanh hệ thống (`applyImmersiveSystemBars()`), và `layoutInDisplayCutoutMode`.
- Mọi bố cục, HUD (`.displayCutoutPadding()`), hệ tọa độ chuẩn hóa `0f..1f`, tỷ lệ hiển thị (`EntityWorldScaleConfig` tham chiếu chiều cao landscape `360.dp`), và vùng chạm tối thiểu (`>= 48.dp` / `>= 52.dp`) phải tối ưu cho màn hình ngang; không đưa lại giả định màn hình dọc (portrait).

---

## 2. Bảo toàn 5 cảnh liền mạch (`WorldScene` & `CameraNavEngine`)

- Bảo toàn đầy đủ **5 cảnh liền mạch** trong `WorldScene` (`app/src/main/java/com/example/model/KnowledgeModels.kt`):
  1. `CENTRAL_MEADOW` (*Cây Tri Thức*) — cảnh trung tâm (`panX = 0f, panY = 0f`)
  2. `STREAM_OF_KNOWLEDGE` (*Suối Nguồn Tri Thức*) — phía trái (`panX = -0.92f, panY = 0.42f`)
  3. `CROSSROADS_OF_KNOWLEDGE` (*Đại Lộ Tri Thức*) — phía phải (`panX = 1.00f, panY = 0f`)
  4. `SKY_OF_KNOWLEDGE` (*Bầu Trời Tri Thức*) — phía trên (`panX = 0f, panY = -1.15f`)
  5. `HILL_OF_KNOWLEDGE` (*Ngọn Đồi Tri Thức*) — chiều sâu phía xa (`panX = 0.18f, panY = -0.09f, zoomMultiplier = 1.65f`)
- Giữ nguyên cơ chế chuyển cảnh camera mượt trong `CameraNavEngine` (`PRE_FADE_OUT` → `PANNING` → `POST_FADE_IN`), khóa tương tác khi `cameraNav.isInputLocked`, và mốc mở khóa cảnh vệ tinh từ Lv 4 (`TreeGeometryHelper.SATELLITE_SCENES_UNLOCK_LEVEL = 4`).
- Không thay thế bằng điều hướng màn hình rời rạc làm đứt mạch chuyển cảnh thế giới.

---

## 3. Bảo toàn 6 mức zoom & lộ trình 16 cấp độ cây

- Bảo toàn đủ **6 nhánh zoom** trên lộ trình 16 cấp độ (`TreeGeometryHelper.levelSpecs` trong `app/src/main/java/com/example/model/TreeGeometryHelper.kt`) cùng cấu hình scale/LOD trong `app/src/main/java/com/example/model/EntityWorldScaleConfig.kt`:
  1. **Stage 1 — `SEEDLING` (Lv 1–3, 1-View):** `stageZoom = 1.80f → 1.62f`
  2. **Stage 2 — `SAPLING` (Lv 4–7, 1-View):** `stageZoom = 1.54f → 1.30f`
  3. **Branch 3A — `WOODY_MATURE` (Lv 8–9, 2-View):** `stageZoom = 1.22f`
  4. **Branch 3B — `WOODY_MATURE` (Lv 10–11, 2-View):** `stageZoom = 1.08f`
  5. **Stage 4 — `ANCIENT` (Lv 12–13, 2-View + Cloud Drift Gap + Insect LOD):** `stageZoom = 0.90f`
  6. **Stage 5 — `GIANT_GREAT` (Lv 14–16, 2-View + Cloud Drift Gap + Insect LOD):** `stageZoom = 0.85f`
- Bảo toàn 3 góc nhìn `TreeCameraView` (`LOWER_ROOT`, `UPPER_CANOPY`, `PANORAMA_OVERVIEW`), chuyển 2 nửa liền mạch không khuyết giữa từ Lv 8+ (`TWO_VIEW_MIN_LEVEL = 8`), và chế độ Insect LOD (`cameraZoom <= 1.00f`, chấm màu touch-through & không gây sát thương).
- Mọi tính toán vị trí/vật lý/sinh vật phải an toàn trên tất cả 6 bậc zoom (xem thêm `EcosystemSparrowSafetyTest.kt`).

---

## 4. Bảo toàn 3 chế độ độ khó (`ParentDifficultyMode`)

- Bảo toàn đủ **3 chế độ độ khó** trong `ParentDifficultyMode` (`KnowledgeModels.kt`) và bảng tham số tập trung trong `DifficultyTuningCatalog` (`app/src/main/java/com/example/model/DifficultyTuning.kt`):
  - `GENTLE` (*Nhẹ nhàng*, 1.5–2.5 tuổi): ít số (3–6 số, phạm vi 1–10), không đảo chiều/biểu thức, gợi ý sau `2.0s`, không chết cây (`minHiddenHealthFloor = 35f`), chạm 1 lần xua sâu, Vẹt Sổ tay dùng `AudioRecord` nhại giọng offline.
  - `DEFAULT` (*Mặc định*, 2.5–5 tuổi): trọn lộ trình 16 cấp độ (1–20), gợi ý sau `7.0s`, đầy đủ sinh thái & Cây Héo Hồi Sinh, Vẹt Sổ tay dùng `SpeechRecognizer`.
  - `SUPER` (*Siêu cấp*, 5+ tuổi): tính nhẩm mở rộng 20 → 30 → 50 từ Lv 4+, tắt gợi ý, chữ nhiễu dấu khi thuần hóa, ong giả trừ điểm, sóc AI tốc độ cao, Vẹt Sổ tay dùng `SpeechRecognizer` với ngưỡng chặt hơn.
- Mọi tham số cân bằng độ khó mới phải đi qua `DifficultyTuning` / `DifficultyTuningCatalog`, không hardcode rải rác làm sai lệch bất kỳ chế độ nào trong 3 chế độ này.

---

## 5. Bảo toàn cơ chế khóa micro độc quyền (Exclusive Microphone Lock)

- Tại mọi thời điểm, **tối đa chỉ một nguồn thu âm được phép chiếm phần cứng micro**. Tuyệt đối không để chồng chéo giữa:
  - `ParrotVoiceMimicEngine` (`AudioRecord` — Sky Parrot & Journal `GENTLE`)
  - Android `SpeechRecognizer` (Journal `DEFAULT` / `SUPER`)
  - `BlowDetector` (`AudioRecord`)
  - `TextToSpeech` / `AudioTrack` (`AudioFeedbackManager` & `ParrotVoiceMimicEngine`)
- Quy tắc bắt buộc khi làm việc với audio/micro:
  - Luôn dừng & giải phóng toàn bộ nguồn thu/phát cũ (`parrotVoiceEngine.stopAll()`, `destroySpeechRecognizerOnMain()`, `blowDetector.stop()`, `JournalParrotEffect.StopAllAudioAndMic`) **trước khi** mở phiên nghe hoặc phát giọng nói mới.
  - Trong `JournalParrotStateMachine` (`JournalParrotEngine.kt`) & `CreatureJournalOverlay.kt`: `GENTLE` chỉ dùng `StartGentleAudioRecord` (không mở `SpeechRecognizer`); `DEFAULT`/`SUPER` chỉ dùng `StartSpeechRecognizer` (không mở `AudioRecord`); không bao giờ tự pass (`AwardSpeciesMastery`) khi thiếu quyền hoặc lỗi nhận dạng.
  - Trong `ParrotVoiceMimicEngine.kt`: giữ nguyên khóa chống dội âm trong pha `MIMICKING` và `POST_PLAYBACK_COOLDOWN_SEC` (`0.35s`), đồng thời giải phóng `AudioRecord` trước khi phát `AudioTrack`.
  - Trong `WorldViewModel.kt`: luôn tạm dừng nhạc nền qua `bgmPlayer.setPausedForMicrophone(...)` khi micro đang nghe, và dừng sạch micro khi `onAppPaused()`, rời `SKY_OF_KNOWLEDGE`, mở overlay (`CreatureJournal`), hoặc `onDispose` / `onCleared()`.

---

## 6. Bắt buộc dùng `safeCoerceIn`

- Sử dụng `safeCoerceIn` trong `app/src/main/java/com/example/model/SafeMathUtils.kt` (hỗ trợ `Float`, `ClosedFloatingPointRange<Float>`, `Int`, `Double`) thay cho `coerceIn` ở mọi phép kẹp tọa độ động, đường bay, giới hạn tán/thân cây, viewport camera/zoom, hoặc bất kỳ khoảng `[min, max]` nào có thể đảo biên (`min > max`) hoặc nhận `NaN` / `Infinity`.
- Không thay đổi hợp đồng an toàn của `SafeMathUtils.kt`: không bao giờ ném `IllegalArgumentException` ("Cannot coerce value to an empty range").

---

## 7. Không mở lại các phần mã đã tắt

Tuyệt đối **không kích hoạt lại**, không nối lại vào vòng lặp mô phỏng/UI, và không gỡ bỏ trạng thái tắt của các thành phần legacy sau:

- **Slingshot** (`SlingshotState` trong `KnowledgeModels.kt`, nhánh đã vô hiệu hóa trong `WorldViewModel.kt`).
- **Dandelion** (`DandelionSeed` trong `KnowledgeModels.kt`, `updatedDandelion = emptyList()` trong `WorldViewModel.kt`).
- **LearningCatalog v1** (`app/src/main/java/com/example/model/LearningCatalog.kt` và `LearningModels.kt` — dữ liệu học v1 cũ đã ngừng sử dụng trong luồng chính).

---

## 8. Quy tắc tách kiến trúc — Không phình to file trung tâm

`WorldViewModel.kt` (~10k+ dòng) và `KnowledgeWorldScreen.kt` (~4.8k+ dòng) đã rất lớn. Khi thêm tính năng hoặc mở rộng cơ chế mới:

- **Không dồn thêm logic nghiệp vụ, state machine, physics, hoặc khối UI lớn** vào `app/src/main/java/com/example/ui/WorldViewModel.kt` hay `app/src/main/java/com/example/ui/screens/KnowledgeWorldScreen.kt`.
- **Tách mới theo trách nhiệm:**
  - **Engine / Physics / State Machine (pure Kotlin):** tạo file riêng trong `app/src/main/java/com/example/model/` (hoặc package con như `model/<feature>/`) để có thể kiểm thử đơn vị độc lập không phụ thuộc Android UI.
  - **State riêng:** đóng gói thành data class / state model riêng thay vì nhồi thêm nhiều trường rời rạc trực tiếp vào `WorldUiState`.
  - **UI / Canvas / Overlay:** tách Composable vào file riêng trong `app/src/main/java/com/example/ui/components/` hoặc `app/src/main/java/com/example/ui/sheets/`.
- `WorldViewModel.kt` chỉ giữ vai trò điều phối mỏng (gọi engine, cập nhật state, kích hoạt side-effect); `KnowledgeWorldScreen.kt` chỉ lắp ghép layer/overlay và chuyển tiếp callback.

---

## 9. Kiểm thử bắt buộc trước khi báo xong

- **Luôn chạy lệnh sau và xác nhận pass trước khi báo cáo hoàn thành:**
  ```bash
  ./gradlew testDebugUnitTest
  ```
- Với mọi engine, quy tắc hoặc bugfix mới, bổ sung unit test tương ứng trong `app/src/test/java/com/example/`.
- Không bao giờ báo "đã pass" nếu lệnh chưa thực sự chạy thành công; nếu môi trường thiếu toolchain (JDK / Android SDK) khiến không thể chạy Gradle, phải nêu rõ lý do bị chặn cho người dùng.

---

## 10. Quy tắc cô lập phạm vi khi sửa từng cảnh (Scene Isolation)

Khi sửa lỗi, tinh chỉnh UI/gesture, hoặc thêm minigame cho một cảnh cụ thể trong 5 cảnh của `WorldScene`:

- **Chỉ đọc và chỉnh sửa đúng file của cảnh đó** (`ui/scenes/`, `model/scenes/`, test riêng của cảnh) và **contract dùng chung** (`app/src/main/java/com/example/model/scenes/WorldSceneContract.kt`, `app/src/main/java/com/example/ui/scenes/WorldSceneContract.kt`) nếu cần bổ sung callback hoặc policy điều phối.
- **Tránh đọc hoặc sửa chéo toàn bộ các cảnh khác** và tuyệt đối **không nhồi ngược** chi tiết vẽ/gesture cảnh phụ vào `KnowledgeWorldScreen.kt` (giữ `KnowledgeWorldScreen.kt` làm lớp điều phối chung, HUD, Overlay và Đồng cỏ chính).

Bản đồ file theo từng cảnh:
- `CENTRAL_MEADOW` (*Cây Tri Thức*): `KnowledgeWorldScreen.kt`, `WorldViewModel.kt`, các engine sinh thái tương ứng trong `model/`.
- `STREAM_OF_KNOWLEDGE` (*Suối Nguồn Tri Thức*): `ui/scenes/StreamOfKnowledgeScene.kt`, `model/scenes/StreamSceneTerrain.kt`, `model/scenes/StreamSceneState.kt`, `model/scenes/StreamSceneEngine.kt`, `model/stream/*`.
- `CROSSROADS_OF_KNOWLEDGE` (*Đại Lộ Tri Thức*): `ui/scenes/CrossroadsOfKnowledgeScene.kt`, `model/SatelliteSceneEngines.kt` (`BoulevardColorEngine`).
- `SKY_OF_KNOWLEDGE` (*Bầu Trời Tri Thức*): `ui/scenes/SkyOfKnowledgeScene.kt`, `ui/components/SkyParrotLayer.kt`, `audio/ParrotVoiceMimicEngine.kt`.
- `HILL_OF_KNOWLEDGE` (*Ngọn Đồi Tri Thức*): `ui/scenes/HillOfKnowledgeScene.kt`.
