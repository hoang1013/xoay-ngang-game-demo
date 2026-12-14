# Sprint D – Bước D1: Bảng Tỷ Lệ Sinh Vật 5 Bậc & Hươu Cao Cổ "Thước Đo Sống" Xuyên 2-View

Chuẩn hóa kích thước toàn bộ sinh vật theo Bảng Tỷ Lệ Hoạt Hình 5 Bậc (tách rạch ròi `visualDp` và `hitboxDp`) và nâng cấp Hươu Cao Cổ thành "thước đo sống" cao vượt khung xuyên từ View 1 lên View 2 ở cấp 8–11 kèm tương tác 2 tầng không cắt khung.

## User Review & Critical Decisions

> [!IMPORTANT]
> Kế hoạch dưới đây bao phủ trọn vẹn 4 hạng mục của Bước D1 (chưa tách ảnh Thân/Lá và chưa làm Con Khỉ đu dây). Nhấn **Proceed** để tôi triển khai và xác nhận biên dịch sạch 0 lỗi bằng `compile_applet`.

- **Mở khóa Hươu Cao Cổ từ Cấp 8**: Hiện tại Hươu Cao Cổ chỉ xuất hiện từ Cấp 12; sẽ mở khóa xuất hiện từ Cấp 8 để người chơi thấy ngay hiệu ứng "Thước Đo Sống" xuyên 2-View ở Lv 8–11 rồi tự động thu tỷ lệ chuẩn dưới gốc Đại Thụ từ Lv 12–16.
- **Tách riêng đường cong zoom cho Côn trùng vs Thú**: Côn trùng Bậc 1A/1B dùng đường cong phóng đại Macro riêng (rõ nét ở Lv 1–3, nhỏ gọn chuẩn tỷ lệ ở 2-View) trong khi Thú nhỏ Bậc 2 giữ ổn định `36..50.dp` xuyên suốt Lv 1–16.
- **Chống nén kích thước Compose cho Hươu > 1.0H**: Dùng ràng buộc kích thước không bị ép bởi khung màn hình (`requiredSize`) và `clip = false` để Hươu cao `1.08H..1.16H` ở Lv 8–11 không bị cắt mép khi trượt camera giữa View 1 và View 2, đồng thời vẫn thu gọn trọn vẹn trong `PANORAMA_OVERVIEW`.

---

## 1. Overview & Core Concept

- **Mục tiêu trải nghiệm**: Tạo cảm giác chênh lệch kích cỡ tự nhiên, rõ ràng giữa các loài (từ Kiến/Ong nhỏ xíu đến Voi/Hươu khổng lồ) nhưng vẫn giữ 100% độ dễ chạm cho ngón tay trẻ nhỏ nhờ vùng chạm tối thiểu `>= 48–52.dp`.
- **Điểm nhấn Lv 8–11 ("Thước Đo Sống")**: Khi Cây Tri Thức đạt giai đoạn Trưởng Thành (2-View), Hươu Cao Cổ đứng dưới bãi cỏ có cổ và đầu vươn vượt lên `worldNormY < 0` và ló rõ vào nửa dưới khung hình View 2 (`UPPER_CANOPY`) gần rìa tán lá — giúp bé cảm nhận chiều cao thực của cái cây một cách trực quan nhất. Khi lên Lv 12–16 (Cổ Thụ / Đại Thụ), Hươu thu về `<= 52% H` để tôn lên sự hùng vĩ của cây Đại Thụ.

---

## 2. User Experience & Visual Design

### Bảng Tỷ Lệ 5 Bậc (Tham chiếu màn ngang `360.dp`, làn `TREE_LEVEL`)
- **Bậc 1A — Siêu nhỏ (Kiến, Ong, Sâu)**: `15..20.dp` ở 2-View (`zoom ~ 1.0f`), `24..32.dp` ở Macro Lv 1–3 (`zoom ~ 1.80f`), trần `<= 11% H`, **hitbox `>= 48.dp`**.
- **Bậc 1B — Côn trùng vừa (Bọ rùa, Bọ cánh cứng, Ốc sên, Bướm)**: `21..28.dp` ở 2-View, `32..42.dp` ở Macro Lv 1–3, trần `<= 14% H`, **hitbox `>= 48.dp`**.
- **Bậc 2 — Sinh vật nhỏ (Ếch nhỏ/lớn, Chuột, Tắc kè, Sóc, Chim sẻ, Gõ kiến)**: ổn định `36..50.dp` xuyên suốt Lv 1–16, trần `<= 22% H`, **hitbox `>= 52.dp`**.
- **Bậc 3 — Sinh vật trung bình (Hải ly, Rắn, Lợn rừng, Sói)**: `58..86.dp`, trần `<= 30% H`.
- **Bậc 4 — Sinh vật lớn (Đại bàng, Hổ, Sư tử, Gấu)**: `95..138.dp`, trần `<= 45% H`.
- **Bậc 5 — Khổng lồ (Voi & Hươu cao cổ thường)**: `145..195.dp`, trần `<= 55% H`.
- **Insect LOD**: Chỉ bật chấm màu khi `cameraZoom <= 1.00f` ở `LOWER_ROOT` (luôn tắt ở `UPPER_CANOPY`).

### Trải nghiệm Hươu Cao Cổ 3 Giai Đoạn & Tương Tác 2 Tầng
1. **Lv 1–7 (1-View)**: Trần an toàn `<= 56% H`, trọn vẹn trong 1 màn hình.
2. **Lv 8–11 (2-View Xuyên Khung)**: Chiều cao Hươu đạt `1.08H..1.16H` theo độ sâu làn đứng; chân chạm cỏ ở View 1 (`worldNormY ≈ 0.64..0.72`), cổ và đầu vươn lên ló vào nửa dưới View 2 (`UPPER_CANOPY`) gần tán lá.
   - **Chạm ở View 1 (`LOWER_ROOT`)**: Giữ nguyên hành vi vui vẻ/xua nhẹ hiện có (cùng hiệu ứng `forestExitProgress` đi sâu vào rừng nhỏ dần).
   - **Chạm đầu Hươu ở View 2 (`UPPER_CANOPY`)**: Không nhảy về View 1; Hươu nhún/lắc đầu vui thích, phát tiếng `playPop`, rung nhẹ tán cây và làm rơi 1–2 chiếc lá nhỏ ngay trên ngọn cây.
3. **Lv 12–16 (Cổ Thụ & Đại Thụ)**: Thu về trần `<= 52% H` (~`165..188.dp`), đứng gọn dưới gốc đại thụ trong `LOWER_ROOT`.

---

## 3. Key Product Decisions & Trade-Offs

- **Đường cong phóng đại riêng cho Bậc 1A/1B và Bậc 2–5**:
  - *Giải pháp*: Tách hàm tính tỷ lệ cho nhóm Côn trùng (độ dốc Macro mạnh ở Lv 1–3) và nhóm Thú/Chim (nén mượt để Bậc 2 giữ ổn định `36..50.dp` suốt Lv 1–16).
  - *Lý do*: Đáp ứng chính xác đồng thời cả dải Macro (`24..42.dp`) của côn trùng lẫn độ ổn định của sinh vật nhỏ.
- **Kích thước khung vẽ vượt 1.0H không bị Compose cắt/nén**:
  - *Giải pháp*: Dùng `requiredSize` cho khung chứa sinh vật có chiều cao vượt màn hình và tắt `clip` tại lớp đồ họa của sinh vật, neo chặt chân theo `BOTTOM_CENTER`.
  - *Lý do*: Trong Compose, `size()` bị ràng buộc tối đa bằng chiều cao `Box` cha (`1.0H`), sẽ làm bẹp hoặc cụt đầu Hươu ở Lv 8–11 nếu không dùng `requiredSize`.
- **Phản hồi chạm đầu Hươu ở View 2 không ép chuyển camera**:
  - *Giải pháp*: Xử lý nhánh riêng trong sự kiện chạm sinh vật khi `kind == GIRAFFE && treeCameraView == UPPER_CANOPY && treeLevel in 8..11` để kích hoạt xung nhún (`attackPulse`), âm thanh `playPop`, rung tán và thả 1–2 chiếc lá rơi.
  - *Lý do*: Giữ trọn bất ngờ khám phá trên tán cây cho trẻ mà không giật camera xuống đất.

---

## 4. Technical Architecture & Data Strategy

### Sơ đồ luồng tính tỷ lệ & tương tác 2 tầng

```
┌──────────────────────────────────────────────────────────────────────┐
│                   EntityWorldScaleConfig (5-Tier)                    │
│ • Phân loại bậc: 1A (<=11%H), 1B (<=14%H), 2 (<=22%H),               │
│   3 (<=30%H), 4 (<=45%H), 5 (<=55%H)                                 │
│ • computeGiraffeDisplaySizePx(treeLevel, depthLane, screenHeightPx): │
│   - Lv 1..7  -> <= 56% H                                             │
│   - Lv 8..11 -> 1.08H..1.16H (Living Ruler xuyên 2-View)             │
│   - Lv 12..16-> <= 52% H (~165..188dp dưới gốc Đại Thụ)              │
│ • isInsectLodActive(): chỉ bật khi LOWER_ROOT & zoom <= 1.00f        │
└───────────────┬───────────────────────────────────┬──────────────────┘
                │                                   │
                ▼                                   ▼
┌───────────────────────────────┐ ┌────────────────────────────────────┐
│     KnowledgeWorldScreen      │ │   EcosystemEngine + WorldViewModel │
│ • Tách visualDp vs hitboxDp   │ │ • Mở khóa spawn GIRAFFE từ Lv 8+   │
│   (>=48dp Bậc 1, >=52dp Bậc 2)│ │ • onTapCreature nhận treeLevel:    │
│ • Hươu Lv 8-11 dùng           │ │   - LOWER_ROOT: hành vi hiện có +  │
│   requiredSize + clip=false   │ │     forestExitProgress rời rừng    │
│   để cổ/đầu ló sang View 2    │ │   - UPPER_CANOPY (Lv 8-11): nhún   │
│ • Thu trọn trong PANORAMA     │ │     đầu vui + playPop + rung tán + │
│                               │ │     rơi 1-2 lá nhỏ (giữ View 2)    │
└───────────────────────────────┘ └────────────────────────────────────┘
```

### Mô hình dữ liệu & Trạng thái
- **Phân bậc tỷ lệ (`CreatureScaleTier`)**: Định nghĩa rõ 6 nhóm (`TIER_1A_TINY_INSECT`, `TIER_1B_MED_INSECT`, `TIER_2_SMALL`, `TIER_3_MEDIUM`, `TIER_4_LARGE`, `TIER_5_GIANT`) kèm `maxHeightFraction` và `minHitboxDp` tường minh.
- **Kết quả chạm sinh vật (`EcosystemTapResult`)**: Bổ sung cờ nhẹ `isGiraffeCanopyPlayfulTap: Boolean = false` để `WorldViewModel` phân biệt chính xác cú chạm đầu Hươu vui thích ở View 2 (phát `playPop`, rung nhẹ tán, thả 1–2 lá rơi) với cú xua thông thường ở View 1.

### Ánh xạ tương tác & Bảo vệ an toàn
- **Vùng chạm (Hitbox)**: Côn trùng Bậc 1A/1B giữ `hitboxDp >= 48.dp`, Thú nhỏ Bậc 2 giữ `hitboxDp >= 52.dp`, Hươu Cao Cổ giữ vùng chạm phủ trọn thân & cổ từ chân đến đầu.
- **Rời màn hình (`forestExitProgress`)**: Nhân `exitScale` trực tiếp lên cả kích thước hiển thị Hươu Cao Cổ ở mọi cấp để hiệu ứng đi sâu vào rừng nhỏ dần hoạt động nhất quán 100%.
