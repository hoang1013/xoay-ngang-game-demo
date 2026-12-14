# Báo Cáo Kỹ Thuật: Kiểm Toán Tọa Độ, Tỷ Lệ & Vật Lý Màn Hình Ngang (Landscape)

> **Phạm vi:** Đọc & đối chiếu toàn bộ mã nguồn hiện tại của dự án *Cây Tri Thức* (đã khóa hướng `android:screenOrientation="sensorLandscape"` trong `app/src/main/AndroidManifest.xml`) với kích thước màn hình ngang tiêu chuẩn **cao `360dp–412dp`** (tỷ lệ `16:9` / `20:9`).
> **Mục đích:** Tài liệu tham chiếu gốc để lập kế hoạch chuẩn hóa tổng thể hệ tọa độ, hình học, vật lý và hitbox.

---

## 1. Hệ tọa độ & Vùng an toàn hiện tại

### 1.1. Các đơn vị tọa độ đang dùng song song
* **Tọa độ thế giới chuẩn hóa (`0f..1f`):** Toàn bộ vị trí thực thể, đường bay, vật lý rơi và bước nhảy lưu dưới dạng `(normX, normY)` rồi nhân trực tiếp với kích thước viewport `normX * wPx`, `normY * hPx` trong `BoxWithConstraints` toàn màn hình (`KnowledgeWorldScreen.kt`).
* **Đơn vị `dp`:** Dùng cho toàn bộ giao diện HUD (`WorldHudOverlay.kt`), kích thước thẻ chữ/số (`OutlinedGlyphToken.kt`), hạt giống, túi số, kích thước chạm tối thiểu (`minTouchPx48 = 48.dp`, `minTouchPx52 = 52.dp`, `meadowMagnetRadiusPx = 78.dp`) và chiều cao tham chiếu `420.dp` ở Đại bàng / Suối Nguồn / Đại Lộ.
* **Đơn vị `px` cứng (legacy chưa chuẩn hóa density/landscape):**
  * `EntityWorldScaleConfig.REFERENCE_SCREEN_HEIGHT_PX = 1800f`
  * `StreamLilyPad.baseRadiusPx` (`13f..33f`) trong `SatelliteSceneEngines.kt`
  * `StreamFrog visualPx.coerceIn(30f, 114f)` và `BoulevardCar visualPx.coerceIn(30f, 152f)` trong `KnowledgeWorldScreen.kt`
  * `badgeOffsetY.coerceAtLeast(120)` trong `KnowledgeWorldScreen.kt:2656`

### 1.2. Cấu hình toàn màn hình & Insets (`MainActivity.kt`)
* `enableEdgeToEdge()`, ẩn thanh hệ thống (`WindowInsetsCompat.Type.systemBars()`, `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`), `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`.
* Lớp vẽ thế giới (`Canvas` + thực thể) phủ kín `100%` khung hình (`0f..1f`), không trừ inset.
* Lớp HUD (`WorldHudOverlay.kt`) dùng `.displayCutoutPadding().padding(horizontal = 10.dp, vertical = 8.dp)`.

### 1.3. Kích thước & Vùng chiếm chỗ của các nút HUD góc (`WorldHudOverlay.kt`)

| Thành phần HUD | Neo (`Alignment`) | Lề mép màn hình | Kích thước thực tế (`dp`) | Dải chiều cao chiếm dụng (tại `360dp`) |
| :--- | :--- | :--- | :--- | :--- |
| **Avatar + Thanh Ngày/Thời tiết** | `TopStart` | `start=10dp, top=8dp` (+cutout) | Avatar `42dp` tròn + 2 nút `40dp` (mở rộng `+108dp` ngang), `spacedBy(6dp)` | `top: 8..50dp` (`0.02..0.14h`) |
| **Sổ tay Sinh vật** (`CreatureJournalTriggerButton`) | Dưới Avatar (`TopStart`) | `top = 8 + 42 + 6 = 56dp` | `48×48dp` | `top: 56..104dp` (`0.16..0.29h`) |
| **La bàn / Chuyển cảnh** (`FloatingSceneNavButton`) | `TopEnd` | `end=10dp, top=8dp` (+cutout) | `52×52dp` tròn | `top: 8..60dp` (`0.02..0.17h`) |
| **Thanh XP/Wave + Quick Level** | `TopEnd` (trái La bàn) | `end=58dp` (trong padding `10dp`), `top=8dp` | Cao `30dp` mỗi pill | `top: 8..38dp` (`0.02..0.11h`) |
| **Nút Lắc cây** (`ShakeTree`) | `BottomStart` | `start=10dp, bottom=8dp` (+cutout) | `48×48dp` tròn | `bottom: 8..56dp` (`0.84..0.98h`) |
| **Nút Thuần hóa** (`RightEdgeTamingButton`, Lv 7+) | `BottomStart` (phải Lắc cây) | `start = 10+48+8 = 66dp, bottom=8dp` | `50×50dp` (badge `offset(+4,-4)dp`) | `bottom: 8..58dp` (`0.84..0.98h`) |
| **Rương gỗ** (`AnimatedWoodenChestButton`) | `BottomEnd` | `end=10dp, bottom=8dp` (+cutout) | `60×60dp` (badge `24..27dp`) | `bottom: 8..68dp` (`0.81..0.98h`) |

### 1.4. Biên vùng chơi hiện tại (Màn chính)
* **Chiều dọc thảm cỏ:** `horizonY = 0.62f` → đáy `1.00f`; 4 làn `DepthLane` từ `0.67f` đến `0.91f`; gốc cây tại `0.71f`.
* **Chiều ngang sinh vật mặt đất:** `0.08f..0.92f` (`MeadowAnimalSeparator.kt`); ếch `0.10f..0.90f` (`0.14f..0.86f` ở `FOREGROUND`); sóc `0.09f..0.91f`.
* **Chiều ngang vật phẩm rơi (`MeadowLanePlacer.kt`):** `FAR_BACK/BACK` `0.12f..0.88f`; `TREE_LEVEL` `0.14f..0.60f`; `FOREGROUND` `0.22f..0.56f`.

---

## 2. Hình học Cây Tri Thức & Thảm cỏ (Màn chính)

### 2.1. Đường chân trời & Các làn thảm cỏ (`EnvironmentCanvas.kt`, `KnowledgeModels.kt`)
* **Đường chân trời:** `horizonY = h * 0.62f + horizonShiftPx` (`navPanY = 0f` → bầu trời `62%`, thảm cỏ `38%` ≈ `137dp` trên màn `360dp`).
* **Mốc mặt đất khác:** `TreeGeometryHelper.TREE_GROUND_Y = 0.71f`; `WorldViewModel.GROUND_Y = 0.81f` (dùng cho despawn lá rụng `ny > 0.85f`).

| `DepthLane` | `groundY` (norm) | `depthScale` (Token/Seed) | `scaleFactor` (`EntityWorldScaleConfig`) | `zIndex` cơ sở |
| :--- | :---: | :---: | :---: | :---: |
| `FAR_BACK` | `0.67f` | `0.78f` | `0.78f` | `1f` |
| `BACK` | `0.75f` | `0.87f` | `0.87f` | `4f` |
| `TREE_LEVEL` | `0.83f` | `0.96f` | `0.96f` | `5f` |
| `FOREGROUND` | `0.91f` | `1.06f` | `1.06f` | `6f` |

### 2.2. Cách vẽ & Tọa độ Cây Tri Thức (`TreeGeometryHelper.kt`, `SpeciesArt2D.kt`)
* **Điểm neo gốc cây:** `TREE_CENTER_X = 0.50f`, `TREE_GROUND_Y = 0.71f` (cách mép đáy `29%`).
* **6 nhánh `cameraZoom` (16 cấp độ):**
  * Stage 1 (`Lv 1–3`): `zoom = 3.50f`, `screenHeightFraction = 0.250..0.500`
  * Stage 2 (`Lv 4–7`): `zoom = 2.20f`, `screenHeightFraction = 0.260..0.500`
  * Stage 3A (`Lv 8–9`): `zoom = 1.60f`, `screenHeightFraction = 0.350..0.500`
  * Stage 3B (`Lv 10–11`): `zoom = 1.20f`, `screenHeightFraction = 0.350..0.500`
  * Stage 4 (`Lv 12–13`): `zoom = 0.95f`, `screenHeightFraction = 0.350..0.500`
  * Stage 5 (`Lv 14–16`): `zoom = 0.65f`, `screenHeightFraction = 0.360..0.500`
* **Công thức vẽ PNG (`KnowledgeTreeCanvas`, `SpeciesArt2D.kt:192–329`):**
  * `stageZoomScale = (cameraZoom / spec.stageZoom).coerceIn(0.45f, 2.2f)`
  * `visibleHeightPx = size.height * animatedHeightFrac * stageZoomScale`
  * `canvasH = visibleHeightPx / spec.pngVisibleHeightRatio`; `canvasW = canvasH * (imgW / imgH)`
  * `leftX = cx - canvasW * 0.5f`; `topY = groundY - canvasH + canvasH * spec.pngBottomPadRatio`
  * Ảnh PNG được cắt thành `stripCount = 24` dải ngang để uốn cong theo gió (`bendWeight = hFromBase²`).
* **Hình học suy diễn thân / tán / miệng (`TreeGeometryHelper.kt`):**
  * `trunkHeightNorm = hFrac * 0.56f` → `crownYNorm = 0.71f - trunkHeightNorm`
  * `canopyCenterYNorm = 0.71f - hFrac * 0.72f`
  * `canopyRadiusXNorm = (hFrac * 0.40f).coerceAtLeast(0.08f)` *(không chia tỷ lệ aspect)*
  * `canopyRadiusYNorm = (hFrac * 0.22f).coerceAtLeast(0.045f)`
  * `treeMouthYNorm = 0.71f - hFrac * 0.46f` (`0.48f..0.60f`)
  * `treeTapBounds`: `halfW = (hFrac * 0.44f).coerceIn(0.11f, 0.24f)`, `topY = (0.71f - hFrac).coerceAtLeast(0.18f)`, `bottomY = 0.69f`
  * `trunkBarkHalfWidthNorm` / `woodpeckerPerchAnchor`: mặc định `DEFAULT_PORTRAIT_ASPECT = 0.46f`, clamp `aspect.coerceIn(0.35f, 1.80f)`.

### 2.3. Cơ chế sinh & Vùng đáp lá / quả / vật phẩm (`WorldViewModel.kt`, `MeadowLanePlacer.kt`, `GroundPhysicsEngine.kt`)
* **Lá rụng (`FallingLeaf`, `WorldViewModel.kt:4059, 1302`):** Spawn `normX = 0.40..0.60`, `normY = 0.38..0.50`, `vx = ±0.12`, `vy = 0.22` (rơi đều không gia tốc + dao động ngang `sin * 0.04f`), despawn khi `ny > GROUND_Y + 0.04f` (`0.85f`).
* **Quả chữ rơi khi lắc cây (`FallingFruit`, `WorldViewModel.kt:4087, 1263`):** Spawn `rawX ∈ [0.24..0.38]` hoặc `[0.62..0.76]` → qua `MeadowLanePlacer.resolveSafeX`, `normY = 0.36f`, `vy = 0.14f`, rơi với `FRUIT_GRAVITY = 2.35f` xuống `targetLane.groundY` rồi chuyển thành `DroppedToken` nảy lên `vy = -0.18f`.
* **Số / Chữ rơi từ bọ (`WorldViewModel.kt:476–523`):** Spawn tại vị trí bọ `(0.12..0.88, 0.24..groundY-0.05)`, `vy = -0.18f / -0.22f`, `vx` lái về `targetSafeX` (`±0.22f / ±0.24f`).
* **Hạt giống chim sẻ thả (`WorldViewModel.kt:566–573`):** Spawn `(0.54f, 0.25f)`, `vy = 0.16f`, `vx` lái về `seedSafeX` (`±0.18f`).
* **Vật lý rơi & trượt (`GroundPhysicsEngine.kt`):**
  * Trọng lực (`normY / s²`): `TOKEN_GRAVITY = 2.65f`, `SEED_GRAVITY = 2.25f`, `BAG_GRAVITY = 2.85f`, `FRUIT_GRAVITY = 2.35f`.
  * Hệ số nảy (restitution): `0.26f / 0.22f / 0.18f`; `MAX_SLIDE_SPEED = 0.32f`.
* **Vùng đáp `X` hợp lệ (`MeadowLanePlacer.kt`):**
  * `FOREGROUND (y=0.91)`: `x ∈ [0.22f, 0.56f]`
  * `TREE_LEVEL (y=0.83)`: `x ∈ [0.14f, 0.60f]`, tránh gốc cây `0.50f ± (0.08f + zoomOutNorm * 0.12f)`
  * `BACK (y=0.75)` & `FAR_BACK (y=0.67)`: `x ∈ [0.12f, 0.88f]`, tránh gốc cây `0.50f ± (0.13f + zoomOutNorm * 0.14f)`
  * Độ rộng ước lượng dùng để chống đè: `tokenVisualWidthNorm = (0.175f / 0.142f) * depthScale`, `seedVisualWidthNorm = 0.106f * depthScale`, `bagVisualWidthNorm = 0.155f * depthScale`.

---

## 3. Vật lý di chuyển & Bước nhảy của sinh vật (Màn chính)

| Loài & File nguồn | Quãng đường ngang (`normX × wPx`) | Độ cao vòng cung (`normY × hPx`) | Thời gian / Tốc độ & Quỹ đạo | Giới hạn vùng di chuyển (`normX`, `normY`) |
| :--- | :--- | :--- | :--- | :--- |
| **Ếch** (`FrogMotionEngine.kt`, `FrogCanvasController.kt`) | Nhỏ (`smallStepForLane`): `FG=0.20f` (`1/5`), `TL=0.143f` (`1/7`), `BK=0.10f` (`1/10`), `FB=0.071f` (`1/14`).<br>Ếch lớn = `2×` (`FG = 0.40f`). | `smallPeak = 0.012f + smallStep * 0.28f` (`FG=0.068f`).<br>Ếch lớn = `smallPeak * 1.55f` (`FG=0.1054f`). | Tổng chu kỳ: `0.5435s` (nhỏ, 46 FPS) / `0.60s` (lớn).<br>Pha trên không: `hopProgress ∈ [0.40..0.68]` (chỉ `~0.15..0.17s`).<br>`nx = lerp(x0,x1,airT)`, `ny = lerp(y0,y1,airT) - sin(airT*π)*peak`. | `x`: `0.14..0.86` (`FG`), `0.10..0.90` (làn khác).<br>`y`: 4 làn `0.67, 0.75, 0.83, 0.91` (`±0.012f` sub-depth).<br>`MIN_SAME_LAYER_FROG_SEP_X = 0.18f`. |
| **Sóc** (`SquirrelEngine.kt`) | Dùng chung `FrogMotionEngine.smallStepForLane(lane)` (`0.071f..0.20f`). | `squirrelHopPeakFor = (0.012f + smallStep * 0.28f) * 0.45f` (`FG = 0.0306f`). | Thời gian 1 bước: `ROAM=0.24s`, `SEEK=0.19s`, `EXIT=0.16s`, `ANGRY=0.22s`, `TAMED=0.20s`. Vòng cung `sin(p*π)*peak`. | `x ∈ [0.09f, 0.91f]`, `y`: 4 làn `DepthLane`.<br>`PICKUP_REACH_X = 0.055f`.<br>Xáo trộn số: `0.11f..0.89f`. |
| **Bọ bay** (`BugFlightEngine.kt`) | Cubic Bezier giữa các điểm đích ngẫu nhiên trong `BugFlightBounds`. | Lượn tự do theo control point, không dùng trọng lực. | `baseSpeed = 0.11..0.18` norm/s × `speedMult` (`NEAR 0.58`, `MID 1.0`, `FAR 1.48`, `FAR_HAZY 2.05`).<br>`duration = (hypot(dx,dy) + 0.35f) / speed`. | `DEFAULT`: `x ∈ [0.14, 0.88]`, `y ∈ [0.18, 0.68]`.<br>Sâu thân cây: bò dọc `vy = -0.018f/s` trong `caterpillarMinY..MaxY`. |
| **Gõ kiến & Chim sẻ** (`EcosystemEngine.kt`, `KnowledgeWorldScreen.kt`) | Gõ kiến bay từ `-0.06 / 1.06` vào `woodpeckerPerchAnchor`.<br>Chim sẻ sà: `x = 0.18..0.80` trong `2.8s`. | Chim sẻ sà: `y = 0.20f + sin(p*π) * 0.14f`. | Gõ kiến: `0.34 norm/s` theo `hypot(dx, dy)`. | Đậu trên vỏ thân cây `TREE_LEVEL` (`woodpeckerPerchAnchor`). |
| **Đại bàng** (`EagleHunterEngine.kt`) | Bay ngang tuần tra 4 lớp độ sâu. | Lượn sóng `sin` nhẹ quanh dải `normY` mỗi lớp. | Tốc độ `normX/s`: `L4=0.045`, `L3=0.085`, `L2=0.145`, `L1=0.230`. | `L4 y: 0.11..0.20`, `L3 y: 0.17..0.28`, `L2 y: 0.21..0.34 (x: 0.16..0.84)`, `L1 y: 0.22..0.37 (x: 0.14..0.86)`.<br>Minigame 5 mồi: Thỏ `(0.16,0.89)`, Sóc `(0.31,0.85)`, Gõ kiến `(0.69,0.83)`, Sẻ `(0.85,0.77)`, Ếch `(0.83,0.90)`. |
| **Thú hệ sinh thái** (`EcosystemEngine.kt`) | Đi bộ ngang từ mép (`-0.08 / 1.08`) vào `0.50 ± (trunkHalfW + offset)`. | Không nhảy (hội tụ `normY -> TREE_GROUND_Y = 0.71f`). | Tốc độ `normX/s`: Ốc sên `0.028`, Voi dạo `0.042`, Kiến `0.072`, Hươu `0.085`, Gấu `0.11`, Rắn `0.12` (leo `0.075`), Lợn/Hải ly/Hổ `0.14`, Voi húc `0.24`. | Điểm tấn công: Lợn/Hải ly/Hổ/Voi `x ∈ [0.20..0.80]`, Gấu `[0.18..0.82]`, Hươu `[0.16..0.84]`, `y = 0.71f`. Voi dạo nền `FAR_BACK/BACK` (`0.67/0.75`). |

---

## 4. Tỷ lệ hiển thị & Vùng chạm (Scale & Hitbox)

### 4.1. Công thức gốc trong `EntityWorldScaleConfig.kt`
```kotlin
finalDisplaySizePx = (baseWorldUnits * cameraZoom * (screenHeightPx / 1800f) * depthLane.scaleFactor)
    .coerceAtLeast(1f)
```
* **Bảng `baseWorldUnits`:**
  * Côn trùng & nhỏ: Ong `40`, Kiến `45`, Sâu/Bọ cánh cứng `60`, Ốc sên `65`, Bướm `75`.
  * Trung bình: Ếch nhỏ / Tắc kè `85`, Chuột `90`, Sóc `90 * 1.05 = 94.5` (đầu Sóc trong tán `×1.38`), Ếch lớn `85 * 1.28 = 108.8`, Chim sẻ / Gõ kiến `110` (`SPARROW_VISUAL_BODY_MATCH_SCALE = 1.58f`), Tổ ong / Tổ kiến `115`.
  * Lớn: Hải ly `145`, Rắn `160`, Lợn rừng `175`, Sói `185`, Đại bàng `210`, Hổ `230`, Sư tử `260`, Gấu `270`, Voi `380`, Hươu cao cổ `520`.
* **Chế độ Insect LOD (`cameraZoom <= 1.20f`):** Chuyển thành chấm màu `3.5dp..6.5dp` và **gỡ bỏ hoàn toàn `pointerInput`** (touch-through).

### 4.2. So sánh Kích thước vẽ thực tế và Hitbox chạm

| Đối tượng | Kích thước vẽ (`visualPx`) | Kích thước Hitbox (`touchPx`) | Ghi chú thực tế tại màn `360dp` (3x = `1080px`) |
| :--- | :--- | :--- | :--- |
| **Ếch / Sóc / Thú Eco / Chim sẻ** | `EntityWorldScaleConfig` (`hPx / 1800f`) | `maxOf(visualPx, 52.dp)` (`48.dp` với Sóc thuần, Cú, Nấm, Tắc kè, Companion) | Ở zoom `1.20f` (`TREE_LEVEL`), ếch vẽ chỉ `~20dp` (`1080/1800 = 0.6`), hitbox bị ép `52dp` (lớn gấp `2.6×` hình vẽ). |
| **Bọ bay (khi không LOD)** | `EntityWorldScaleConfig * bugSizeMultiplier` (`GENTLE = 1.15f`) | `maxOf(visualPx + 18.dp, 52.dp)` | Bị co rút tương tự do `hPx / 1800f`. |
| **Đại bàng tuần tra (World)** | `(38 + scaleT * 102)dp * (hPx / 420dp)`, clamp `34..156dp` | `maxOf(visualPx + 28dp, 112dp [L2] / 52dp [khác])` | Dùng mốc `hPx / 420dp`, **không đồng bộ** với `EntityWorldScaleConfig`. |
| **Thẻ Số / Chữ (`OutlinedGlyphToken`)** | Box cố định `86×86dp` (biểu thức ≥3 ký tự: `98×86dp`), scale nội bộ theo `depthLane.depthScale` (`0.78..1.06`) | Chính box `86×86dp` / `98×86dp` + `SmartAnswerMagnet` bán kính `78.dp` | Không co theo `hPx` hay `cameraZoom`. |
| **Hạt giống (`UnboxedSeedToken`)** | Box cố định `66×66dp` (icon `38..44dp` × `depthScale`) | `66×66dp` | Không co theo `hPx` hay `cameraZoom`. |
| **Túi Số (`NumberBagMeadowItem`)** | Box cố định `80×80dp` | `80×80dp` | Không co theo `hPx` hay `cameraZoom`. |
| **Miệng cây nhận thẻ (`WorldViewModel.kt`)** | Vòng hiển thị `visibleHeightPx * 0.14f` (`24..54px` bán kính) | `hypot(normX - 0.50f, normY - mouthY) < R`: Token `0.28 / 0.19 / 0.15` (`GENTLE / DEF / SUPER`), Seed `0.21f`, Bag `0.22f` | Tính trên không gian chuẩn hóa → tạo vùng ăn **elip dẹt ngang gấp >2×**. |

---

## 5. Tổng quan nhanh các màn chơi phụ

| Màn phụ | Vùng spawn & Hình học (`SatelliteSceneEngines.kt`, `KnowledgeWorldScreen.kt`) | Biên trên / dưới & Kích thước thực thể | Ảnh hưởng bởi tỷ lệ ngang 16:9 / 20:9 |
| :--- | :--- | :--- | :--- |
| **Suối Nguồn** (`STREAM_OF_KNOWLEDGE`) | `SKY_RATIO = 0.20f`; 12 trục `normY ∈ [0.245f, 0.935f]`; `axisDepthScale = 0.56..1.14`. Sông chéo `0.675 - 0.245*u + sin*0.052`, `halfW = 0.071..0.255`. 10 lá sen `y = 0.275..0.905`. | Biển nhiệm vụ `TopCenter` (~`90..100dp` ≈ `0.25..0.28h`).<br>Thanh 4 nút đếm (`SPATIAL_COUNT_GRASS`) ở `BottomCenter` (`padding=8dp`, cao `~64..70dp` ≈ `0.81..1.00h`).<br>Ếch: `(50/64dp) * (hPx/420dp) * depthScale`, clamp `30..114px`; hitbox `maxOf(visual, 52dp)` + magnet `72dp`. | • Biển trên đè trục 0 (`0.245f`); thanh 4 nút đáy đè trục 9–11 (`0.81..0.935f`).<br>• `LILY_PADS.baseRadiusPx = 13f..33f` là raw `px` (không nhân `density`).<br>• `frogVisualHalfWidthNorm = (0.084/0.068)*depthScale` (định chuẩn cho màn dọc) đẩy ếch giãn ngang quá rộng.<br>• Bước nhảy ngang `stepBase = 0.09..0.16 * wPx` (`72..128dp`) trong khi khoảng cách giữa 2 trục dọc chỉ `~22dp`. |
| **Đại Lộ** (`CROSSROADS_OF_KNOWLEDGE`) | `HORIZON_NORM_Y = 0.62f`; `ROAD_TOP_HALF_WIDTH = 0.058f`; `ROAD_BOTTOM_HALF_WIDTH = 0.29f`; `perspT = depthT^1.42f`; `normY = 0.62 + 0.38*perspT`; `normX = 0.50 ± halfW*0.49f`; `scale = 0.28 + 0.96*perspT`. | Biển màu `TopCenter` (`maxW=316dp`, `minH=48dp`, `top=8dp`).<br>Xe despawn khi `depthT > 1.15f` hoặc `< -0.02f`.<br>Xe: `104dp * (hPx/420dp) * proj.scale`, clamp `30..152px`; hitbox `maxOf(visual, 52dp)`. | • Đường chỉ cao `38% * 360dp ≈ 137dp` nhưng đáy rộng `0.58 * 800dp ≈ 464dp` → phối cảnh rất bè.<br>• Tốc độ `0.17..0.23 depthT/s` (`×1.38` ở `SUPER`) trên đoạn dọc quá ngắn làm xe lao nhanh qua màn hình.<br>• Clamp `visualPx.coerceIn(30f, 152f)` bằng raw `px` khiến xe lớn nhất ở màn 3x bị bóp trần còn `~50.6dp`. |
| **Bầu Trời** (`SKY_OF_KNOWLEDGE`) | Hiện chỉ render **1 con Vẹt tĩnh** tại `(0.45f, 0.42f)` với `cameraZoom = 1.6f` (`KnowledgeWorldScreen.kt:1572`). Ná cao su đang **tạm tắt** tại `WorldViewModel.kt:1256`. | Code cũ (`WorldViewModel.kt:4528–4558`): xuất phát `(0.18f, 0.56f)`, `pullX ∈ [-0.14, 0.14]`, `pullY ∈ [0, 0.18]`, `vx = -pullX*5.2 + 0.65`, `vy = -pullY*7.5 - 0.55`. | Khi kích hoạt lại, vận tốc chuẩn hóa sẽ bay quá nhanh theo trục X (`wPx`) và chạm mép trên (`hPx`) rất sớm. |
| **Ngọn Đồi** (`HILL_OF_KNOWLEDGE`) | Hiện chỉ hiện banner `"Sắp ra mắt"` tại `TopCenter`. Hoa bồ công anh (`DandelionSeed`) đang **tạm tắt** tại `WorldViewModel.kt:1258`. | Code cũ (`WorldViewModel.kt:4561–4577`): spawn `x = 0.78 + idx*0.03`, `y = 0.66f`, `vx = -0.14..-0.22`, `vy = -0.18..-0.24`. | Khi kích hoạt lại, `vy = -0.24` bay thoát mép trên sau `~2.5s` trên chiều cao `360dp`. |

---

## 6. Danh sách các bất hợp lý / lỗi tọa độ trên màn hình ngang (`360dp–412dp`)

1. **Sinh vật màn chính bị co nhỏ ~45–60% do `REFERENCE_SCREEN_HEIGHT_PX = 1800f` (`EntityWorldScaleConfig.kt:158`):**
   * Mốc `1800px` được hiệu chỉnh cho chiều cao màn dọc (`1800–2400px`). Khi chuyển sang màn ngang (`360–412dp` ≈ `720–1236px`), tỷ lệ `screenHeightPx / 1800f` giảm mạnh (`0.40..0.68`), làm thú bị teo nhỏ trong khi hitbox chạm bị ép tối thiểu `52dp`. Đồng thời không đồng nhất với Đại bàng / Suối / Đại Lộ đang dùng mốc `hPx / 420.dp`.
2. **Thẻ số/chữ (`86dp`), Túi số (`80dp`), Hạt giống (`66dp`) cố định `dp` gây chồng chéo dọc nghiêm trọng:**
   * Khoảng cách giữa 2 làn `DepthLane` chỉ là `0.08 * hPx ≈ 28.8..33dp`, trong khi 1 thẻ `OutlinedGlyphToken` cao `86dp` (che gần 3 làn). Tại `FOREGROUND` (`0.91 * 360 = 327.6dp`), đáy thẻ rơi xuống `370.6dp` — **bị cắt ra ngoài mép dưới màn hình**.
3. **`MeadowLanePlacer.kt` cắt cụt ~40% vùng thảm cỏ bên phải vì quy ước HUD màn dọc:**
   * `maxXForLane` vẫn chặn `FOREGROUND <= 0.56f` và `TREE_LEVEL <= 0.60f` (để né cụm Rương + Sổ tay cũ). Hiện Sổ tay đã chuyển lên góc trên-trái, còn Rương gỗ (`60dp`) trên màn ngang chỉ chiếm `~8%` mép phải (`>= 0.91f`). Ngoài ra `tokenVisualWidthNorm` (`0.142..0.175f`) và `occlusionHalfWidth` (`0.08..0.27f`) quá lớn khi nhân với `wPx` màn ngang.
4. **Bước nhảy Ếch & Sóc bị dẹt phẳng và lao ngang quá nhanh (`FrogMotionEngine.kt`, `SquirrelEngine.kt`):**
   * Quãng nhảy ngang nhân `wPx` (`0.20f` = `~160dp` với ếch nhỏ/sóc, `0.40f` = `~320dp` với ếch lớn ở `FOREGROUND`), nhưng độ cao vòng cung nhân `hPx` (`0.068f..0.105f` = `~24..38dp` cho ếch; `0.0306f` = chỉ `~11dp` cho sóc) trong thời gian bay rất ngắn (`0.15..0.24s`), tạo cảm giác trượt/dịch chuyển ngang thiếu tự nhiên.
5. **Lỗi bất đẳng hướng (Anisotropy) ở hình học Cây, Bọ bay & Vùng thả miệng cây:**
   * `TreeGeometryHelper.canopyRadiusXNorm = hFrac * 0.40f` và `treeTapBounds.halfW = (hFrac * 0.44f).coerceIn(0.11f, 0.24f)` không chia cho tỷ lệ khung hình → vùng chạm cây và vùng đặt tổ ong / trứng bướm phình rộng tới `~400dp` dù ảnh PNG cây chỉ rộng `~160–200dp`.
   * `trunkBarkHalfWidthNorm` / `woodpeckerPerchAnchor` giữ mặc định `DEFAULT_PORTRAIT_ASPECT = 0.46f` và giới hạn `aspect.coerceIn(0.35f, 1.80f)` (cắt cụt máy 20:9 `~2.22`), làm `EcosystemEngine` tính sai điểm đậu chim gõ kiến và điểm dừng tấn công thân cây.
   * `WorldViewModel.endDraggingToken/Seed/Bag` dùng `hypot(normX - 0.50f, normY - mouthY) < R` tạo vùng thả hình elip dẹt ngang gấp `>2×`. `BugFlightEngine` dùng `hypot(dx, dy)` làm bọ bay ngang nhanh gấp đôi bay dọc.
6. **Xung đột vị trí thực thể với HUD & lỗi dùng raw `px`:**
   * **Minigame Đại bàng (`EagleHunterEngine.kt`):** Vị trí `Rabbit (0.16, 0.89)` đè lên cụm Lắc cây + Thuần hóa (`BottomStart`); `Frog (0.83, 0.90)` chạm sát Rương gỗ (`BottomEnd`).
   * **Badge luật ăn số (`KnowledgeWorldScreen.kt:2656`):** `badgeOffsetY.coerceAtLeast(120)` dùng hằng `120px` cứng (`40dp` ở 3x), dễ chồng HUD trên.
   * **Suối Nguồn:** `StreamLessonSignboard` (`~95dp`) che trục `0` (`0.245f`); `StreamGrassCountChoicesBar` (`~70dp`) che trục `9..11` (`0.81..0.935f`).
   * **Raw `px` clamp:** `BoulevardCar` (`coerceIn(30f, 152f)`), `StreamFrog` (`coerceIn(30f, 114f)`), `StreamLilyPad.baseRadiusPx` (`13f..33f`) không nhân `density`, làm kích thước bị bóp méo trên màn hình mật độ cao (`xxhdpi/xxxhdpi`).
7. **Tỷ lệ phân chia Bầu trời / Thảm cỏ chưa tối ưu cho màn ngang (`horizonY = 0.62f`):**
   * Bầu trời chiếm `62%` trong khi toàn bộ thảm cỏ, 4 làn sâu, vật phẩm rơi, sinh vật mặt đất và thanh nút đáy bị nén chặt vào `38%` (`~137dp` tại `360dp`), là nguyên nhân nền dẫn đến chồng lấn theo chiều dọc.
