# BẢNG ĐẶC TẢ CƠ CHẾ HOẠT ĐỘNG HIỆN TẠI (CURRENT SYSTEM SPECIFICATION)

> Tài liệu phân tích kỹ thuật phản ánh **100% trạng thái mã nguồn hiện tại** của dự án **Cây Tri Thức** (chỉ đọc – không sửa đổi mã nguồn), tổng hợp kiến trúc, cấu trúc module, logic nghiệp vụ/công thức, tính năng đang chạy thực tế và các điểm nghẽn/rủi ro tồn đọng.

---

## 1. Tổng quan & Kiến trúc hệ thống

### 1.1. Bài toán phần mềm giải quyết
**Cây Tri Thức** (`applicationId = com.aistudio.vuonthuchuso.krmqwx`) là ứng dụng giáo dục tương tác ngoại tuyến (offline-first) trên Android dành cho trẻ mầm non/tiểu học nhỏ tại Việt Nam:
- **Học đếm & thứ tự tăng dần (1–20):** Xua bọ bay tạo số trên thảm cỏ, kéo-thả số nhỏ nhất hiện có vào "miệng cây" để nuôi Cây Tri Thức lớn qua 16 cấp độ (5 giai đoạn).
- **Học bảng chữ cái tiếng Việt 29 chữ (có dấu Ă, Â, Đ, Ê, Ô, Ơ, Ư) & ghép vần:** Lắc cây/nhặt hạt chữ cái để mở khóa, ghép chữ thuần hóa/triệu hồi 10 loài vật đồng hành.
- **Nhận diện giọng nói & khám phá sinh vật:** Nghe phát âm chuẩn và tập đọc tên 24 loài trong Sổ tay sinh vật (trừ `MEADOW_GRASS`).
- **Tư duy nhân quả sinh thái:** Chăm sóc sức khỏe ẩn của cây (dọn trứng sâu/tổ kiến/tổ ong, đuổi côn trùng/thú hại, giữ côn trùng có ích) và tham gia các minigame phản xạ (Đấu Ếch tức giận, Đấu Sóc tức giận).

### 1.2. Công nghệ & Thư viện đang sử dụng thực tế
| Lớp hệ thống | Công nghệ / API đang dùng trong mã nguồn | Ghi chú |
|---|---|---|
| Ngôn ngữ & Build | Kotlin `2.2.10`, AGP `9.1.1`, Compose BOM `2024.09.00` (compileSdk 36, minSdk 24) | Bật `buildConfig`, khóa màn hình `portrait` |
| UI & Đồ họa | Jetpack Compose + Material 3 + `Canvas` 2D tự vẽ (`SpeciesArt2D`, `EcosystemArt2D`, `EnvironmentCanvas`) + 16 ảnh cây (`tree_01..16.png`) + 3 ảnh nền/mascot | Không dùng XML layout |
| State & Concurrency | `ViewModel`, `MutableStateFlow`, `collectAsStateWithLifecycle`, Kotlin Coroutines | Kiến trúc MVVM + luồng dữ liệu một chiều (UDF) |
| Lưu trữ bền vững | `androidx.datastore:datastore-preferences` (`cay_tri_thuc_progress`) | Không dùng Room, Firestore hay Cloud backend |
| Âm thanh & Giọng nói | Android `TextToSpeech` (`vi-VN`), `SpeechRecognizer`, `AudioTrack` (`MODE_STATIC` tổng hợp sóng sin/FM SFX) | Cần quyền `RECORD_AUDIO` cho Sổ tay |
| Cảm biến & Media | `SensorManager` (Linear Acceleration, Accelerometer, Gyroscope), `PickVisualMedia` (chọn ảnh đại diện từ máy) | Không dùng thư viện ngoài cho ảnh |
| Kiểm thử | JUnit4 + Robolectric (`ExampleUnitTest.kt`, `ExampleRobolectricTest.kt`) | — |
| **Đã khai báo/chú thích nhưng KHÔNG chạy** | Firebase/Room/Retrofit/Coil/CameraX/Location bị comment trong `app/build.gradle.kts`; `navigation-compose` có trong Gradle nhưng không tạo `NavHost`; `metadata.json` có `MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API` nhưng **0 lời gọi API/AI** | Toàn bộ hệ thống chạy cục bộ 100% |

### 1.3. Sơ đồ luồng hoạt động tổng thể

```text
[Người dùng tương tác (Chạm / Kéo-thả / Lắc máy / Nói micro)]
        │
        ├──► MotionSensorManager (Gyro/Accel) ──► ViewModel.onDeviceShake()
        ├──► SpeechRecognizer (Sổ tay) ─────────► SpeechFuzzyMatcher ──► ViewModel.onJournalSpeciesSpoken()
        └──► Compose Gestures (KnowledgeWorldScreen / HUD / Modals) ──► WorldViewModel (Intent handlers)
                                                                              │
  ┌───────────────────────────────────────────────────────────────────────────┘
  ▼
[Vòng lặp 60fps: KnowledgeWorldScreen (withFrameNanos, dt ≤ 0.05s)]
  └──► WorldViewModel.stepSimulation(dt)
         ├── Kiểm tra WorldPauseEngine (đóng băng khi mở Overlay; trễ hồi phục 1.0s)
         ├── EnvironmentCycleEngine (Ngày/Đêm 10p-4p, Mưa 20s-60s)
         ├── BugFlightEngine + NumberWavePlanner (4 lớp độ sâu, giới hạn <= 10 số)
         ├── GroundPhysicsEngine + MeadowLanePlacer (Trọng lực, 4 làn đất, tránh vật cản)
         ├── FrogMotionEngine (Ếch hậu mưa, tiến hóa 12 bọ, Đấu Ếch tức giận)
         ├── SquirrelEngine (Sóc tự nhiên trộm số, Đấu Sóc 5 lượt, Sóc thuần hóa)
         ├── EcosystemEngine (12 loài, Tổ kiến/Tổ ong, hiddenHealth 0..100)
         └── Phát Side-effects:
               ├──► _uiState: MutableStateFlow<WorldUiState> ──► Render 2D Canvas + HUD
               ├──► AudioFeedbackManager (TTS tiếng Việt + SFX AudioTrack)
               └──► ProgressRepository (DataStore Preferences bất đồng bộ)
```

---

## 2. Cấu trúc tệp & Vai trò từng module

### 2.1. Cấu hình, Điểm vào, Dữ liệu, Âm thanh & Cảm biến
| Tên file | Chức năng chính | Phụ thuộc vào file/API nào |
|---|---|---|
| `app/build.gradle.kts` | Cấu hình Android SDK 24..36, Compose, KSP, Secrets plugin, danh sách dependency thực tế & chú thích | `gradle/libs.versions.toml`, Google Services/Secrets plugins |
| `AndroidManifest.xml` | Khai báo quyền `RECORD_AUDIO`, query `TTS_SERVICE`/`RecognitionService`, khóa `portrait`, `allowBackup="true"` | `MainActivity`, `strings.xml`, `mipmap/*`, `xml/*` |
| `MainActivity.kt` | Khởi tạo `VuonThuTheme`, `enableEdgeToEdge()`, gắn `LifecycleEventObserver` bật/tắt cảm biến & `blowDetector` theo `ON_RESUME`/`ON_PAUSE` | `WorldViewModel`, `KnowledgeWorldScreen`, `MotionSensorManager`, `BlowDetector` |
| `data/ProgressRepository.kt` | Đọc/ghi DataStore `cay_tri_thuc_progress` (~28 keys: XP, kỷ lục cấp, túi chữ cái số lượng, ếch/sóc/thú thuần hóa, PIN, âm lượng...) | `DataStore<Preferences>`, `KnowledgeCatalog`, `TamingCatalog`, `KnowledgeModels` |
| `audio/AudioFeedbackManager.kt` | Tổng hợp SFX bằng `AudioTrack` (`MODE_STATIC`: pop, boing, chime, swoosh, fanfare, zap, rain/wind ambient, slap) + `TextToSpeech` `vi-VN` | `android.media.AudioTrack`, `android.speech.tts.TextToSpeech` |
| `audio/BlowDetector.kt` | Thu âm `AudioRecord` tính RMS biên độ gió thổi vào micro *(hiện không được gọi `startListening` ở bất kỳ màn hình nào)* | `android.media.AudioRecord` |
| `audio/SpeechFuzzyMatcher.kt` | Chuẩn hóa Unicode NFD bỏ dấu tiếng Việt & tính độ tương đồng Levenshtein (`>= 0.65f`) cho bài tập nói tên loài | `java.text.Normalizer` |
| `sensor/MotionSensorManager.kt` | Gộp `TYPE_LINEAR_ACCELERATION`, `TYPE_ACCELEROMETER` (lọc thông cao alpha=0.8), `TYPE_GYROSCOPE` để bắt 2 chu kỳ lắc (`ShakeCycleDetector`) | `android.hardware.SensorManager`, Coroutines `Channel` |

### 2.2. Tầng Domain & Simulation Engines (`model/`)
| Tên file | Chức năng chính | Phụ thuộc vào file/API nào |
|---|---|---|
| `model/KnowledgeModels.kt` | Toàn bộ schema dữ liệu runtime: `WorldUiState`, `WorldPhase`, `WorldScene`, `TreeStage`, `SpeciesId` (25 loài), `DepthLane` (4 làn), `ActiveBug`, `DroppedToken`, `ActiveFrog`, `EcosystemState`, `SavedProgress`, `FrogDuelRules` | `KnowledgeCatalog`, `TamingLetterSystem`, `EcosystemEngine`, `SquirrelEngine` |
| `model/KnowledgeCatalog.kt` | Bảng 29 chữ cái tiếng Việt & cách đọc, chữ số 1–20, ánh xạ 1 chữ -> 1 loài (cho Rương Gỗ), tọa độ nét vẽ, phân tầng `TreeStage` theo XP | `KnowledgeModels` (`TreeStage`, `SpeciesId`) |
| `model/TreeGeometryHelper.kt` | Bảng 16 `TreeLevelSpec` (`tree_01..16`, `stageZoom`, ngưỡng XP), hitbox tán/gốc, neo đậu cho Cú/Tắc kè/Gõ kiến/Sóc, ma trận màu 24 dải theo `hiddenHealth` | `R.drawable.tree_01..16`, `TreeStage` |
| `model/EnvironmentCycleEngine.kt` | Điều phối chu kỳ Ngày/Đêm (10p lên đêm, 4p về sáng) và Mưa tự động (tích tụ 20s, tạnh 60s, cân bằng số lần mưa ngày/đêm) | Không phụ thuộc ngoài |
| `model/BugFlightEngine.kt` | Sinh & cập nhật bọ bay 4 lớp độ sâu (`NEAR`, `MID`, `FAR`, `FAR_HAZY`), hiệu ứng bay từ xa phóng to, đường bay sin/số 8/zigzag/lượn vòng, đậu lá, cap 7 con lớp trước & ngừng đôn lên khi có 10 số dưới cỏ | `KnowledgeModels`, `TreeGeometryHelper` |
| `model/NumberWavePlanner.kt` | Sinh giá trị số cho wave bọ (tăng dần 1..10 ở cấp 1–7, ngẫu nhiên không trùng ở cấp 8+) và đồng bộ số rơi tuần tự khi đập bọ | `KnowledgeModels` |
| `model/GroundPhysicsEngine.kt` | Vật lý rơi trọng lực (`1.45f`), nảy thấp (hệ số `0.24f`, tối đa 2 lần), dạt tránh vật cản cho token, hạt & túi số | `KnowledgeModels`, `MeadowLanePlacer`, `TreeGeometryHelper` |
| `model/MeadowLanePlacer.kt` | Xếp item vào 4 làn cỏ cân bằng, dạt khỏi vùng thân cây ở làn sau, giới hạn dải ngang HUD `[0.22..0.78]` ở `FOREGROUND`, góc nghiêng `[-45°..45°]` | `KnowledgeModels`, `TreeGeometryHelper` |
| `model/FrogMotionEngine.kt` | Chuyển động nhảy theo bước chuẩn màn hình dọc (`1/5, 1/7, 1/10, 1/14`), lệch pha 2 ếch `>= 3.5s`, chế độ đấu tức giận (nhảy 1s, dừng 1s nhắm), húc văng vật phẩm cùng làn | `KnowledgeModels`, `TreeGeometryHelper` |
| `model/SquirrelEngine.kt` | Vòng đời Sóc tự nhiên (cấp >= 7, nhảy 2–4 bước liên tiếp, rình 30–120s trộm 1 số), Minigame Sóc tức giận (5 vòng, AI dò-loại, xáo trộn 5 số), Sóc thuần hóa (ló đầu tán cây, trèo thân, nhặt số nhỏ nhất) | `KnowledgeModels`, `FrogMotionEngine`, `TreeGeometryHelper`, `MeadowLanePlacer` |
| `model/EcosystemEngine.kt` | Mô phỏng 12 loài sinh thái phân cấp 1..16, chuỗi tổ kiến->gõ kiến và tổ ong->gấu/voi, tính toán sát thương/hồi phục `hiddenHealth` (0..100) | `KnowledgeModels`, `TreeGeometryHelper`, `MeadowLanePlacer` |
| `model/TamingLetterSystem.kt` | Danh mục `TamingCatalog` (10 con vật + công thức chữ cái + cấp mở khóa), `LetterDropPlanner` (trọng số 65/25/10), tiến hóa `Ếch con` -> `Ếch cụ` (12 bọ), `WorldPauseEngine` | `KnowledgeModels`, `KnowledgeCatalog` |
| `model/EntityWorldScaleConfig.kt` | Quy chuẩn scale hiển thị & touch target tối thiểu 48dp theo `TreeStage` và `DepthLane` | `KnowledgeModels`, `EcosystemEngine` |
| `model/LearningModels.kt` & `LearningCatalog.kt` | *(Mã di sản v1 không còn sử dụng)* Các model thẻ học tập cũ `AnimalKind`, `Routes` | Không có file runtime nào gọi tới |

### 2.3. Tầng ViewModel, Giao diện & Đồ họa (`ui/`)
| Tên file | Chức năng chính | Phụ thuộc vào file/API nào |
|---|---|---|
| `ui/WorldViewModel.kt` | Lõi điều phối trạng thái (4.391 dòng): `stepSimulation(dt)`, kéo-thả token/ếch/túi/súng, thưởng XP, hồi sinh cây, thuần hóa/triệu hồi, minigame Ếch/Sóc, đồng bộ DataStore | Tất cả Engines trong `model/`, `ProgressRepository`, `AudioFeedbackManager`, `MotionSensorManager`, `BlowDetector` |
| `ui/screens/KnowledgeWorldScreen.kt` | Màn hình chính duy nhất (2.298 dòng): chạy vòng lặp `withFrameNanos`, vẽ cây 24 dải PNG + sinh vật + côn trùng theo `zIndex`, xử lý `pointerInput` kéo-thả, điều hướng 5 cảnh phụ, quản lý mở/đóng Modals & `BackHandler` | `WorldViewModel`, toàn bộ `ui/components/*` & `ui/sheets/*`, `ActivityResultContracts.RequestPermission` |
| `ui/components/EnvironmentCanvas.kt` | Vẽ bầu trời ngày-hoàng hôn-đêm, mặt trời/trăng/sao, mây, cầu vồng, mưa & tia chớp | `Canvas`, `EnvironmentCycleEngine` |
| `ui/components/SpeciesArt2D.kt` | Bộ vẽ vector 2D (`Canvas`) cho 25 loài, biểu cảm cây chết, hiệu ứng mờ xám (`BlendMode.SrcIn`) dùng cho thú chưa đủ chữ | `KnowledgeModels`, `TreeGeometryHelper` |
| `ui/components/EcosystemArt2D.kt` | Bộ vẽ 12 loài sinh thái (Sâu đo, Kiến, Ốc sên, Gõ kiến, Diều hâu, Lợn rừng, Hải ly, Báo, Rắn, Gấu, Hươu cao cổ, Voi), trứng bướm, tổ kiến, tổ ong, lá rụng | `EcosystemEngine`, `SpeciesArt2D` |
| `ui/components/AnimalTamingMiniPanel.kt` | Bảng Thuần hóa & Triệu hồi 2 bước (Lưới icon màu/xám + Rung & báo chữ thiếu; Bảng ghép chữ vào ô trống & khay chữ cái; nút Gọi lại thú sau hồi sinh) | `TamingLetterSystem`, `SpeciesSprite2D`, `OutlinedGlyphToken` |
| `ui/components/OutlinedGlyphToken.kt` | Vẽ token Số/Chữ cái viền trắng nổi bật trên thảm cỏ, Hạt cây, Túi số 10 bọ, và các icon tròn trên HUD | `Canvas`, `KnowledgeCatalog`, `EcosystemColorPalette` |
| `ui/components/WorldHudOverlay.kt` | HUD nổi: thanh XP & nút test nhanh `[-]`/`[+]` Lv.1–16, badge Minigame Sóc/Ếch, nút Lắc cây dự phòng, nút Sổ tay/Rương/Triệu hồi/Hồ sơ/Cài đặt, thanh chuyển 5 cảnh | `WorldUiState`, `TreeGeometryHelper`, `ProfileAvatarView`, `OutlinedGlyphToken` |
| `ui/components/GentleHintCallout.kt` | Bong bóng gợi ý nổi kèm chấm sáng định hướng lúc mới chơi hoặc khi cây cần giúp đỡ | `WorldUiState` |
| `ui/components/ProfileAvatarView.kt` | Hiển thị avatar linh vật mặc định hoặc ảnh tùy chọn từ bộ nhớ máy (`BitmapFactory`) | `SpeciesSprite2D`, `BitmapFactory` |
| `ui/components/WorldConfettiOverlay.kt` | Hiệu ứng pháo giấy rơi khi lên cấp / thắng lớn / hồi sinh | `Canvas` |
| `ui/sheets/WorldModals.kt` | Modal `WoodenChestModal` (Hòm đồ dùng chữ cái triệu hồi 1 chạm kiểu cũ & trồng hạt) và `CreatureJournalModal` (Sổ tay sinh vật + `SpeechRecognizer`) | `WorldViewModel`, `SpeciesSprite2D`, `SpeechRecognizer`, `SpeechFuzzyMatcher` |
| `ui/sheets/ProfileAndSettingsModals.kt` | Modal Hồ sơ (`ProfileModal`, `PickVisualMedia` lưu ảnh cục bộ) và Cài đặt (`SettingsModal` khóa mã PIN 4 số: âm lượng, chế độ phụ huynh, độ trễ ếch, reset tiến độ) | `WorldViewModel`, `ProgressRepository`, `PickVisualMedia` |
| `ui/theme/{Color,Theme,Type}.kt` | Bảng màu Material 3 sáng/tối và cấu hình font hệ thống `VuonThuTypography` | Material 3 |

---

## 3. Cơ chế xử lý cốt lõi (Business Logic & Data Flow)

### 3.1. Quản lý State, Tạm dừng (Global Pause) & Lưu trữ
- **State tập trung:** Toàn bộ trò chơi nằm trong `WorldUiState`. `KnowledgeWorldScreen` tính `isAnyOverlayOpen = showChest || showJournal || showAvatar || showSettings || state.tamingPanel.isOpen` và gọi `viewModel.setOverlayPaused(isAnyOverlayOpen)`.
- **Cơ chế tạm dừng (`WorldPauseEngine`):**
  - Khi `isPausedByOverlay == true`, `stepSimulation(dt)` **thoát sớm ngay đầu hàm** (đóng băng mọi vật lý, chu kỳ ngày/đêm, bọ, ếch, sóc, sát thương sinh thái), nhưng các `rememberInfiniteTransition` ở UI vẫn chạy giúp cây cối và thú giữ nhịp thở/đung đưa tại chỗ.
  - Khi đóng overlay, `WorldPauseEngine.RESUMPTION_GRACE_SEC = 1.0f` đếm ngược; trong 1 giây ân hạn này chuyển động vật lý vẫn tạm giữ trước khi tiếp tục các hành động dang dở.
- **Lưu trữ DataStore (`ProgressRepository`):** Mọi thay đổi XP, chữ cái, loài thuần hóa, tiến hóa ếch, cài đặt đều ghi bất đồng bộ xuống `cay_tri_thuc_progress` (Preferences DataStore). **Không có Firestore, Room hay lời gọi AI/LLM nào trong runtime** (chỉ dùng `SpeechRecognizer` gốc của Android kết hợp `SpeechFuzzyMatcher` để khớp chuỗi chữ thường không dấu với ngưỡng `>= 0.65f`).

### 3.2. Công thức XP, Tăng trưởng 16 cấp & Tưới/Cho ăn
- **16 cấp trên 5 giai đoạn & 6 mức Zoom (`TreeGeometryHelper`):**
  - `SEEDLING` (Lv 1–3, `zoom=3.50`): `0, 10, 20 XP`
  - `SAPLING` (Lv 4–7, `zoom=2.20`): `30, 60, 90, 120 XP` (Mở khóa 5 cảnh phụ từ Lv 4; mở khóa Bảng Thuần hóa/Triệu hồi & Sóc tự nhiên từ Lv 7)
  - `WOODY_MATURE` nhánh 3A (Lv 8–9, `zoom=1.60`): `150, 200 XP` (Mở khóa Gõ kiến, Diều hâu, Ếch cụ sau mưa)
  - `WOODY_MATURE` nhánh 3B (Lv 10–11, `zoom=1.20`): `250, 305 XP` (Mở khóa Tổ kiến, Tổ ong, Lợn rừng, Hải ly, Báo đốm, Rắn, Gấu)
  - `ANCIENT` (Lv 12–13, `zoom=0.95`): `360, 505 XP` (Mở khóa Hươu cao cổ, Voi rừng)
  - `GIANT_GREAT` (Lv 14–16, `zoom=0.65`): `650, 800, 950 XP`
  - Chuyển mức zoom thực hiện mượt trong `STAGE_ZOOM_TRANSITION_MS = 1500ms`.
- **Công thức thưởng XP & Growth Boost:**
  - `xpPerBug = if (growthBoostSec > 0f) 15 else 10`
  - Kéo thả số `v`: chỉ nhận khi `v <= min(các số đang nằm trên thảm cỏ)` và thả gần miệng cây (`hypot < 0.19f`). Thưởng `+10/+15 XP`, hồi sức khỏe cây `+3f`, cộng `+12s` `growthBoostSec` (trần `60f`). Nếu kéo số lớn hơn `minNumber`, cây bật cơ chế từ chối (`treeHalfSuckPhase = 1f`), hất số về thảm cỏ kèm `rejectedUntilMs = now + 900ms`, không có XP.
  - Túi số (10 bọ): `+100` XP (hoặc `+150` XP khi có boost), `+20s` boost, `+10f` health.
  - Hạt chữ cái / hoàn thành thuần hóa `+15 XP` (nhặt chữ cái `+5 XP`, triệu hồi từ Hòm `+10 XP`, trồng Hạt Tri Thức `+20 XP`, Hoa khác `+15 XP`, gõ Chuột Đồng `+5 XP`, đọc đúng tên loài trong Sổ tay `+15 XP`).

### 3.3. Cơ chế Bọ bay, Đếm số & Giới hạn 10 số trên thảm cỏ
- **4 lớp độ sâu (`BugDepthLayer`):** `NEAR` (z=3.8, x1.0 tốc độ, scale 1.0), `MID` (z=3.4, x1.35, scale 0.72), `FAR` (z=2.3, x1.8, scale 0.44, mờ 0.8dp & nhạt 0.32), `FAR_HAZY` (z=1.7, x2.3, scale 0.25, mờ 1.4dp & nhạt 0.56). Chỉ `NEAR` và `MID` đập được (`isSwattable == true`).
- **Ràng buộc số lượng:** Tối đa `10` bọ trên màn hình và tối đa `7` bọ ở 2 lớp trước (`NEAR + MID`).
- **Triết lý tối đa 10 số trên thảm cỏ:**
  - Khi số lượng token số dưới thảm cỏ `>= 10`, `BugFlightEngine.stepLayerTransitions` **chặn thăng cấp bọ** từ `FAR`/`FAR_HAZY` lên `MID`/`NEAR`; đồng thời `WorldViewModel` tự giải tán bớt các bọ ở lớp xa và ngăn sinh wave mới.
  - Chiến lược gán số (`NumberWavePlanner`): ở Lv 1–7 (`SEEDLING`/`SAPLING`), đập bất kỳ bọ nào cũng luôn rớt ra số tiếp theo nhỏ nhất theo thứ tự tăng dần `1..10`; từ Lv 8 trở lên rớt ngẫu nhiên trong `1..10` không trùng nhau.

### 3.4. Chu kỳ Ngày/Đêm, Thời tiết & Hệ sinh thái cây
- **Chu kỳ môi trường (`EnvironmentCycleEngine`):**
  - Ngày -> Đêm: `600s` (10 phút, tốc độ `1/600` mỗi giây); Đêm -> Ngày: `240s` (4 phút, tốc độ `1/240` mỗi giây).
  - Mưa tự động: tích tụ `20s` (`RAIN_INCREASING`), tạnh `60s` (`RAIN_CLEARING`), đếm cân bằng giữa mưa ngày và mưa đêm.
- **Sức khỏe ẩn (`hiddenHealth: 0f..100f`):** Không hiện thanh HP; ảnh cây (`tree_01..16.png`) được cắt vẽ làm **24 dải ngang** đổi ma trận màu theo ngưỡng:
  - `100..70`: Xanh tươi nguyên bản.
  - `69..35`: Ngọn chuyển vàng nhạt dần, rụng lá vàng mỗi lần bị tấn công.
  - `34..1`: Vàng đậm/nâu úa, cành rũ (`droopScaleY` giảm dần), rụng lá nhiều.
  - `<= 0` (`isTreeDead = true`): Cây khô xám nâu, ngừng gió (`Wind=0`), ngưng rơi chữ/số mới, toàn bộ sâu bọ & thú giải tán.
- **Chuỗi phản ứng sinh thái (`EcosystemEngine`):**
  - **Lv 1+:** `INCHWORM` (-2.0 / 2.5s), `ANT` (-1.5 / 3.0s), `SNAIL` (-1.5 / 3.0s). Áp đặt quy tắc **không xuất hiện đồng thời**: chỉ tối đa 1 con thuộc nhóm `{Sâu, Kiến, Ốc sên}` ở trên màn hình tại một thời điểm, và **khi xua đuổi không rớt ra số**.
  - **Lv 8+:** `WOODPECKER` (-3.5 / 1.5s) & thiên địch `EAGLE` (0 sát thương, bay vào xua Gõ kiến).
  - **Lv 10+:** Kiến lởn vởn tạo `ANT_NEST` (không trừ máu trực tiếp nhưng gọi thêm Gõ kiến); Ong/Bọ đậu tạo `BEEHIVE` (-1.5 / 4.0s, dụ `FOREST_BEAR` -8.0 / 3.0s & kích động `FOREST_ELEPHANT` húc cây -15.0 / 4.0s); `WILD_BOAR` (-5.0 / 2.5s), `BEAVER` (-4.5 / 2.0s), `TIGER_LEOPARD` (-7.0 / 3.0s), `SNAKE` (săn chim sẻ, không hại cây).
  - **Lv 12+:** `GIRAFFE` (-6.0 / 2.5s) và `FOREST_ELEPHANT`.
- **Hồi sinh cây (`onReviveDeadTreePressed`):** Chuyển toàn bộ thú đang thuần hóa (`tamedAnimalIds`, `tamedFrogCount`, `hasTamedGreenWoodpecker`) thành kho thú lưu trữ (`storedTamedAnimalIds`, `storedTamedFrogCount`) + hoàn trả chữ cái cấu thành tên chúng qua `TamingCatalog.collectLettersForRebirth`; đặt lại `tamedFrogEatenCounts` về `0` (ếch được gọi lại luôn bắt đầu là `Ếch con`); đặt `XP = 0` (Lv 1, `zoom = 3.50f`) sau `1350ms`.

### 3.5. Cơ chế Ếch, Sóc & Bảng Thuần hóa/Triệu hồi
- **Ếch sau mưa & Ếch thuần hóa (`FrogMotionEngine`):**
  - Đợt ếch hoang xuất hiện khi `weatherProgress` hạ xuống `<= 0.38f` sau một cơn mưa kéo dài `>= 1.2s` (từ mức `> 0.45f`), kéo dài `120..180s`.
  - **Phân tầng sau mưa:** Lv 1–7 chỉ xuất hiện `SMALL_FROG` (Ếch con); từ **Lv 8 trở lên** mới xuất hiện thêm `LARGE_FROG` (Ếch cụ).
  - **Bước nhảy chuẩn theo làn:** `FOREGROUND = 1/5`, `TREE_LEVEL = 1/7`, `BACK = 1/10`, `FAR_BACK = 1/14` chiều rộng màn hình; Ếch cụ nhảy 1x hoặc 2x bước nhỏ. Hai ếch bình tĩnh luôn giữ độ lệch pha nhảy `>= 3.5s` và không đứng chồng trên cùng một làn.
  - **Minigame Đấu Ếch:** Chạm `>= 3` lần trong `4s` vào ếch hoang (khi không trong đấu Sóc) kích hoạt đấu `20..30s`. Người chơi chỉ được đập **đúng con bọ mà ếch đang khóa mục tiêu** (`FrogDuelRules.canSwatBug`). Nếu thắng (`playerScore >= 3` hoặc hơn điểm khi hết giờ), nhận `NumberBagItem` (10 bọ) và thuần hóa thêm 1 `SMALL_FROG` (tối đa 5 ếch thuần hóa).
  - **Ếch thuần hóa:** Tồn tại vĩnh viễn trên cỏ, có thể **gọi nhiều con**, chạm vào sẽ nhảy né ra chỗ khác, **kéo-thả được** giữa các làn như token; tự bắt bọ (trừ Ong) để nhả số thưởng; ăn đủ **`12` bọ (`FROG_BUGS_TO_EVOLVE = 12`)** từng con tiến hóa thành `LARGE_FROG` (Ếch cụ). Mọi ếch mới triệu hồi hoặc gọi lại sau hồi sinh luôn bắt đầu là `Ếch con`.
- **Sóc tự nhiên, Minigame Sóc & Sóc thuần hóa (`SquirrelEngine`):**
  - **Sóc tự nhiên (`treeLevel >= 7`):** Nhảy thành chuỗi `2..4` bước liên tiếp (bước ngang bằng `smallStepForLane`, độ cao đỉnh parabol = `0.45x` ếch nhỏ), lang thang `30..120s` rồi tiếp cận trộm `1` số trên cỏ chạy mất.
  - **Minigame Sóc tức giận:** Chạm **trên 3 lần liên tiếp (`>= 4` lần trong `4.0s`)** vào sóc tự nhiên kích hoạt đấu `5` lượt (`DUEL_WIN_MIN_SCORE = 3`): giải tán mọi bọ và thú sinh thái (rơi số ra cỏ), giữ lại tối đa `~5` số trên cỏ và xáo trộn vị trí 1 lần. Mỗi khi người chơi kéo đúng số nhỏ nhất cho cây ăn: `+1` điểm cho người chơi, bổ sung ngay `1` số mới lớn hơn tất cả số hiện có (`max + random(1..2)`), xáo trộn lại vị trí toàn bộ số trên cỏ 1 lần. Sóc điên không đi thẳng tới đáp án mà dùng AI **dò-loại** (`inspectedTokenUids`): chạm thử các số ngẫu nhiên trên cỏ để loại trừ trước khi tìm ra số nhỏ nhất; khi người chơi đang kéo số nhỏ nhất, sóc chuyển sang chạy loạn (`isConfusedRoaming`). Thắng `>= 3/5` lượt tặng `NumberBagItem` + mở khóa thuần hóa `tame_squirrel`.
  - **Sóc thuần hóa (`TamedSquirrelHelperState`):** Bình thường chỉ **ló đầu khỏi tán lá cây** (`PEEKING_IN_CANOPY`), định kỳ mỗi `3.6s` nhảy trườn dọc theo thân cây xuống đất (`CLIMBING_DOWN_TRUNK`), nhảy nhiều bước thấp tới nhặt **số nhỏ nhất**, nhảy về gốc cây, trèo thân lên nạp số cho cây (tạm dừng nếu minigame đang diễn ra).
- **Bảng Thuần hóa / Triệu hồi 2 bước (`AnimalTamingMiniPanel` & `TamingLetterSystem`):**
  - Mở khóa từ **Lv 7**. Gồm 10 công thức (`tame_frog`, `tame_woodpecker`, `tame_rabbit`, `tame_squirrel` ở Lv 7; `tame_turtle` Lv 9; `tame_parrot` Lv 10; `tame_owl` Lv 11; `tame_kitten` Lv 12; `tame_puppy` Lv 13; `tame_chameleon` Lv 14). **Cú Đêm** chỉ đậu trên cây khi `treeLevel >= 7`.
  - Lưới chọn thú: thú đủ chữ hiển thị đủ màu, thú thiếu chữ bị **phủ mặt nạ xám (`BlendMode.SrcIn`)** — chạm vào **không mở bảng ghép**, chỉ rung ngang và đọc TTS tên các chữ cái còn thiếu.
  - Tỷ lệ rơi chữ cái từ lắc cây/hạt chim sẻ (`LetterDropPlanner`): `65%` rơi chữ thuộc công thức thú mục tiêu tiếp theo (ưu tiên chữ còn thiếu), `25%` thú chưa mở khác, `10%` toàn bảng 29 chữ.

---

## 4. Danh sách tính năng đang hoạt động thực tế

1. **Vòng đời Cây Tri Thức 16 cấp (5 giai đoạn & 6 mức camera zoom mượt):** Tăng/giảm XP, cho cây ăn số tăng dần/túi số, cây từ chối số sai, lắc cây (cảm biến vật lý hoặc nút dự phòng trên màn hình) để rụng hạt chữ/số, rụng lá, suy kiệt ẩn máu theo 24 dải ảnh và hồi sinh cây từ trạng thái chết khô.
2. **Hệ thống Kéo-Thả & Đếm số trên 4 làn chiều sâu:** Bọ bay 4 lớp độ sâu có hiệu ứng mờ/tỉ lệ xa gần, giới hạn tối đa 10 số trên cỏ, chống chồng lấn giữa các vật thể và cây.
3. **5 Cảnh tương tác (mở từ Lv 4) & BackHandler hệ thống:** Đồng cỏ trung tâm, Bầu trời (Vẹt), Dưới lòng đất (4 Kiến K-I-Ê-N & Chuột đồng thò thụt +5 XP), Ao cá (8 lá súng mang số & Ếch), Đường làng (Rùa/Cún/Mèo).
4. **Hành vi Ếch & Minigame Đấu Ếch:** Ếch xuất hiện sau mưa (chỉ Ếch con ở Lv 1–7, thêm Ếch cụ từ Lv 8+), Minigame đập đúng bọ mục tiêu giành Túi Số 10 bọ + Ếch thuần hóa, gọi nhiều Ếch thuần hóa (kéo thả được, chạm để nhảy, tự tiến hóa thành Ếch cụ ở mốc 12 bọ).
5. **Hành vi Sóc & Minigame Đấu Sóc 5 lượt:** Sóc tự nhiên từ Lv 7+ nhảy 2–4 bước liên tục và trộm số sau 30–120s; chạm >= 4 lần mở Đấu Sóc 5 lượt với cơ chế xáo trộn 5 số + AI dò số; Sóc thuần hóa chỉ lộ đầu ở tán lá, định kỳ trèo thân xuống cỏ gắp số nhỏ nhất mang về cây.
6. **Hệ sinh thái 12 loài & Chuỗi phản ứng:** Sâu/Kiến/Ốc sên xuất hiện đơn lẻ luân phiên (không tạo số khi đuổi), Chim sẻ thưởng hạt, Bướm đẻ trứng, Tổ kiến gọi Gõ kiến, Diều hâu đuổi Gõ kiến, Tổ ong dụ Gấu & chọc giận Voi rừng, Chim gõ kiến xanh thuần hóa bảo vệ gốc (chặn 50% Kiến).
7. **Bảng Thuần hóa / Triệu hồi & Hòm đồ:** Ghép đầy đủ chữ cái theo tên loài để triệu hồi/gọi lại sau hồi sinh; Hòm đồ trồng Hạt Tri Thức / Hoa khác.
8. **Sổ tay Sinh vật, Hồ sơ, Cài đặt Phụ huynh & Tạm dừng toàn cục:** Tự động đóng băng khi mở bất kỳ bảng nào và hồi phục sau 1s; đọc TTS tiếng Việt, SFX tổng hợp; Sổ tay tập phát âm tên 24 loài qua micro; đổi ảnh đại diện từ thư viện (`PickVisualMedia`); cài đặt âm lượng, độ trễ ếch, độ khó phụ huynh bảo vệ bằng PIN 4 số; bảng test nhanh `Lv.X/16` (`-` / `+`) ngay góc trên HUD.

---

## 5. Điểm nghẽn & Rủi ro tiềm ẩn

### 5.1. Mã thừa / Tính năng đã vô hiệu hóa còn sót lại
- **Module học v1 không dùng tới:** `LearningCatalog.kt` (435 dòng) và `LearningModels.kt` (80 dòng chứa `AnimalKind`, `Routes`) hoàn toàn bị cô lập, không được gọi ở đâu.
- **Navigation Compose thừa:** `libs.androidx.navigation.compose` vẫn được biên dịch vào APK trong `app/build.gradle.kts` dù toàn bộ chuyển cảnh chỉ dùng biến trạng thái `WorldScene` + `BackHandler`.
- **Súng cao su (`Slingshot`) & Bồ công anh (`Dandelion`) bị vô hiệu hóa nửa vời:** `WorldViewModel.kt` chủ động xóa `dandelionSeeds = emptyList()` và đóng băng `slingshot` ở mỗi frame, UI không còn vẽ nhưng vẫn giữ lại toàn bộ cấu trúc dữ liệu `SlingshotState`, `DandelionSeed`, và 4 hàm public (`updateSlingshotPull`, `releaseSlingshot`, `triggerDandelionBlow`, `onTapDandelionSeed`).
- **`BlowDetector` chạy ngầm không hoàn chỉnh:** `MainActivity` gọi `blowDetector.stop()` ở `ON_PAUSE`, `WorldViewModel` giữ `blowIntensity` và `onCleared()` tắt detector, nhưng **không có nơi nào gọi `blowDetector.startListening()`** nên tính năng thu gió thổi qua mic thực chất là mã chết.
- **Hàm/biến dư thừa khác:** `TreeGeometryHelper.treeColorMatrixValues()`, `canopyWiltColorMatrixValues()`, `SquirrelEngine.runningBounceOffsetY()`, và `EcosystemState.antLingerSec` (luôn bị reset về `0f`).

### 5.2. Xung đột logic nghiệp vụ giữa các phần chỉnh sửa nhiều lần
- **Lỗ hổng 2 luồng triệu hồi (`WoodenChestModal` vs `AnimalTamingMiniPanel`):** Trong `WoodenChestModal`, hàm `summonFromChestLetter` vẫn cho phép người chơi **chỉ dùng 1 chữ cái đơn lẻ** (ánh xạ qua `KnowledgeCatalog.speciesForLetter`) để triệu hồi thẳng thú (ví dụ dùng 1 chữ `S` gọi Sóc, 1 chữ `E` gọi Ếch) — **bỏ qua hoàn toàn** điều kiện mở khóa Lv 7 và quy trình ghép tên nhiều chữ cái của `AnimalTamingMiniPanel`.
- **Nút lắc cây dự phòng luôn hiện (`WorldHudOverlay`):** Có biến `@Suppress("UNUSED_EXPRESSION") hasShakeSensor` nhưng nút `hud_shake_fallback` vẫn hiển thị cố định trên màn hình dù thiết bị có cảm biến gia tốc thật.
- **Bình luận KDoc mâu thuẫn với code hồi sinh:** KDoc hàm `recallStoredTamedAnimal` trong `WorldViewModel` ghi chú *"giữ lại tiến hóa Ếch cụ"*, trong khi code thực thi đặt lại `bugsEaten = 0` (luôn gọi lại là `Ếch con`).
- **Tự động tính đậu bài nói khi thiết bị lỗi Micro (`CreatureJournalModal`):** Khối `catch` khi gọi `SpeechRecognizer.startListening()` hoặc khi `isRecognitionAvailable == false` sẽ **tự động gọi `onMasteredSpecies`** (tặng +15 XP mà không cần người dùng nói đúng).

### 5.3. Điểm nghẽn hiệu năng (Performance Bottlenecks)
- **Tái kết xuất Compose 60fps trên một đối tượng State khổng lồ:** `stepSimulation(dt)` phát ra một `WorldUiState` mới ở mỗi frame (~16.6ms) chứa hàng chục danh sách (bọ, token, lá rụng, thú, ếch, sóc), kích hoạt recomposition ở `KnowledgeWorldScreen` và toàn bộ các lớp Overlay/HUD con. `KnowledgeWorldScreen` còn gọi `System.currentTimeMillis()` trực tiếp trong thân `@Composable`.
- **Cấp phát bộ nhớ đồ họa lặp lại trong `onDraw`:** Cây Tri Thức vẽ 24 dải ảnh rời kèm `ColorMatrixColorFilter` và `FloatArray(20)` tính lại trong `TreeGeometryHelper` cùng `saveLayer` trên mỗi dải/sprite mờ (`BugDepthLayer.FAR/FAR_HAZY`, `BlendMode.SrcIn`), dễ gây sụt khung hình (GC churn) trên thiết bị tầm trung.
- **Quản lý `AudioTrack` chưa tối ưu (`AudioFeedbackManager`):** Mỗi lần phát âm thanh SFX đều khởi tạo mới hoàn toàn một `AudioTrack(MODE_STATIC)` + mở coroutine gọi `Thread.sleep(...)` để giải phóng, không có pool hay giới hạn đồng thời — nếu trẻ chạm liên tục (đập bọ/xáo số) có thể cạn tài nguyên AudioTrack native của Android.

### 5.4. Rủi ro bảo mật & Quyền riêng tư
- **Lưu trữ mã PIN phụ huynh dạng bản rõ (Plaintext):** `PARENT_PIN` (mặc định `"1234"`) lưu trực tiếp không mã hóa/băm trong Preferences DataStore (`ProgressRepository.kt`), và `SettingsModal` hiển thị trực tiếp gợi ý `"Mã PIN mặc định: 1234"`.
- **Cho phép sao lưu tự động (`android:allowBackup="true"`):** Toàn bộ file DataStore (gồm tên bé, đường dẫn ảnh đại diện nội bộ, mã PIN phụ huynh) có thể bị trích xuất qua ADB backup trên các máy bật debug hoặc sao lưu đám mây nếu không giới hạn trong `backup_rules.xml` / `data_extraction_rules.xml`.
- **Để lộ công cụ test lên UI chính:** Thanh tăng/giảm cấp nhanh `[-]` / `[+]` (`Lv.X/16`) trong `WorldHudOverlay` đang hiển thị công khai trên giao diện chơi thật, cho phép nhảy thẳng lên cấp 16 bằng 1 chạm mà không qua khóa phụ huynh hay flag `BuildConfig.DEBUG`.
