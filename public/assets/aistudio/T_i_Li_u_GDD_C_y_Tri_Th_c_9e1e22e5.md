# TÀI LIỆU THIẾT KẾ TRÒ CHƠI (GDD) & PROMPT - DỰ ÁN: CÂY TRI THỨC

## 1. MÔ TẢ CHUNG VỀ TRÒ CHƠI & PROMPT AI STUDIO

### GDD-01 - 1. Mục đích & Đối tượng: Mục tiêu cốt lõi
**Mô tả:** Hỗ trợ trẻ 2-5 tuổi (đặc biệt giai đoạn 2-4 tuổi) vừa học vừa chơi, tiếp thu tự nhiên cùng lúc: Chữ cái, Con số, Thứ tự tăng dần, Phản xạ, Thế giới động thực vật và Quy luật tương tác sinh thái.

**Prompt Code:** `Target Audience: Toddlers 2-5 years old. Zero-text UI philosophy.`

---

### GDD-02 - 1. Mục đích & Đối tượng: Triết lý giao diện (Zero-Text UI)
**Mô tả:** Trẻ 2-4 tuổi chưa biết đọc nên loại bỏ hoàn toàn văn bản hướng dẫn rườm rà. Thay thế 100% bằng hoạt cảnh 2D trực quan, mô phỏng vật lý (đàn hồi, bật nảy), biểu tượng lớn và phản hồi âm thanh tức thì.

**Prompt Code:** `Use 2D flat vector graphics, 2D physics simulation (gravity, bounce/restitution), large touch targets.`

---

### GDD-03 - 2. Bố cục Màn hình (Portrait): Tỷ lệ khung hình & Góc máy
**Mô tả:** Màn hình dọc (Portrait) cho điện thoại và máy tính bảng Android. Góc nhìn rộng (Wide-angle): Thảm cỏ phẳng chiếm khoảng 1/3 phía dưới màn hình, 2/3 phía trên là bầu trời rộng thoáng. Mầm cây và động vật có tỷ lệ nhỏ gọn để chừa nhiều khoảng đất trống cho số/chữ rơi xuống.

**Prompt Code:** `Portrait orientation, bottom 1/3 flat green meadow, top 2/3 sky. Wide camera view.`

---

### GDD-04 - 2. Bố cục Màn hình (Portrait): Cụm UI Góc trên & Góc dưới
**Mô tả:** - Góc trên trái: Nút Avatar hồ sơ của bé + 2 thanh kéo Thời gian (Ngày/Đêm) và Thời tiết (Nắng/Mưa).
- Góc trên phải: Đồng hồ kim hiển thị giờ + Nút Bánh răng cài đặt hệ thống.
- Góc dưới phải: Rương gỗ (lưu trữ hạt giống, chữ cái, vật phẩm) + Sổ tay sinh vật (lưu thẻ bài động vật & giọng đọc của bé).

**Prompt Code:** `Top-left: Avatar + Day/Night slider + Weather slider. Top-right: Clock + Gear icon. Bottom-right: Wooden Chest + Creature Journal book.`

---

### GDD-05 - 3. Hệ thống Môi trường: Thanh kéo Ngày/Đêm & Thời tiết
**Mô tả:** - Trạng thái mặc định cố định: Buổi sáng, nắng ráo, có mây nhẹ, gió thổi 1-2 chiếc lá bay qua.
- Khi bé kéo thanh trượt sang Đêm hoặc Mưa gió: Bầu trời chuyển tối/đổ mưa kèm đồng hồ xoay giờ, kích hoạt các loài sinh vật đặc trưng (Đom đóm, Cú mèo, Ếch, Ốc sên).
- Cơ chế tự hồi phục: Sau khi thay đổi, môi trường sẽ từ từ chuyển về trạng thái mặc định (Sáng, Nắng ráo) trong vòng 15 phút.

**Prompt Code:** `State machine for environment: Default (Morning/Sunny). Custom state auto-reverts to Default smoothly over 15 minutes (900 seconds).`

---

### GDD-06 - 4. Tiến trình Cây Tri Thức: Khởi tạo Mầm cây (Onboarding)
**Mô tả:** Từ màn hình chờ có nút Play hình tròn -> Chuyển cảnh hạ từ bầu trời xuống thảm cỏ trống -> Bé chạm vào 4 con côn trùng đang bay -> Chim sẻ sà xuống ăn côn trùng và để lại bãi phân chứa hạt giống -> Mưa nhỏ tự động rơi trong 5 giây -> Mầm Cây Tri Thức nhú lên.

**Prompt Code:** `Onboarding sequence: Tap Play -> Camera pans down -> Tap 4 bugs -> Bird swoops & drops seed -> 5s rain -> Sapling sprouts.`

---

### GDD-07 - 4. Tiến trình Cây Tri Thức: Cây Cổ Thụ (World Tree) & Mở rộng
**Mô tả:** Giữ 1 Cây Tri Thức duy nhất làm biểu tượng tiến độ học tập (Hạt mầm -> Cây non -> Cây trưởng thành -> Cây cổ thụ). Càng học nhiều cây càng to, ra hoa kết trái định kỳ:
- Tán cây vươn cao: Mở khóa tầng mây/bầu trời.
- Rễ đâm sâu: Mở khóa lòng đất (kiến, giun, củ quả).
- Mở khóa ngang: Khi cây đủ lớn, bé vuốt sang trái/phải để qua khu vực Hồ cá hoặc Đường xá cạnh thảm cỏ.

**Prompt Code:** `4 Evolution stages based on XP. Unlockable adjacent scenes (Fish Pond, Road, Underground, Sky) via horizontal/vertical swipe.`

---

### GDD-08 [MỚI] - 5. Cơ chế Học Số & Vật lý: Rơi Số & Kéo thả hấp thụ theo thứ tự Nhỏ -> Lớn
**Mô tả:** - Khi đập côn trùng hoặc đẩy sâu khỏi cây, các Con số sẽ văng ra và rơi xuống mặt đất.
- Bé phải kéo thả (Drag & Drop) các con số trên đất vào Cây Tri Thức theo đúng thứ tự TỪ NHỎ ĐẾN LỚN (Ascending Order) để cây hấp thụ và tăng tốc độ sinh trưởng.
- Phản hồi vật lý khi kéo sai: Nếu kéo số lớn vào trước khi số nhỏ trên đất được ăn hết, cây sẽ có hiệu ứng 'hút nửa vời' (phình nhẹ rồi khựng lại) và ĐẨY BẬT con số đó văng ngược ra đất, nảy tưng tưng vài nhịp (damping bounce) rồi nằm yên.

**Prompt Code:** `Number Absorption Mechanic: Dropped numbers sit on ground. Must drag into Tree in strict ascending order (min value first). If wrong order: play 'half-suck reject' animation, eject number with 2D impulse + gravity + restitution (bounces 3-4 times on grass before stopping).`

---

### GDD-09 [MỚI] - 5. Cơ chế Mini-game: Thi diệt bọ cùng đàn Ếch (Phản xạ & Tốc độ)
**Mô tả:** - Khi xuất hiện Ếch xanh (1 hoặc nhiều con cùng lúc), trò chơi kích hoạt phần thi bắt bọ giữa Bé và Ếch.
- Cơ chế khóa mục tiêu: Ếch sẽ nhắm vào một con bọ và hiện tín hiệu cảnh báo trên con mồi đó. Người chơi phải nhanh tay chạm đập bọ trước khi ếch phóng lưỡi đớp mất.
- Phân cấp tốc độ theo kích thước ếch (có biến config tinh chỉnh sau):
  + Ếch nhỏ (Small Frog): Mất 1.0 giây kể từ lúc hiện cảnh báo mới phóng lưỡi đớp mồi.
  + Ếch to (Big Frog): Chỉ mất <= 0.5 giây kể từ lúc cảnh báo để phóng lưỡi đớp mồi.
- Phần thưởng: Nếu kết thúc đợt, số lượng bọ người chơi bắt được > số lượng ếch ăn mất, hệ thống sẽ thưởng một dãy số rơi xuống đất để bé kéo vào cây tăng XP.

**Prompt Code:** `Frog Bug-Catching Competition: Multiple frogs (Small & Big). Frog locks onto a bug (show target warning indicator). Timer Delay_SmallFrog = 1.0s, Delay_BigFrog = 0.5s (configurable parameters). If player taps before timer expires, player gets point & number drop; else frog tongue snaps bug. If Player_Score > Frog_Score, spawn bonus number sequence.`

---

### GDD-10 - 6. Sổ tay & Tối ưu Tài nguyên: Sổ tay Giọng nói (Fuzzy STT) & Đồ họa Offline
**Mô tả:** - Sổ tay sinh vật: Bé đọc tên con vật vào mic. Dùng Android Speech-to-Text kết hợp so khớp mờ (Fuzzy Matching ngưỡng 65%) để chấp nhận cả giọng nói ngọng của trẻ.
- Đồ họa: Khởi tạo sẵn (Pre-generate) các loài sinh vật dạng PNG tách nền và đóng gói trực tiếp vào APK để chạy 100% Offline, không tốn Token API.

**Prompt Code:** `Integrate Android Built-in TTS (Vietnamese) and SpeechRecognizer (STT) with Levenshtein distance >= 0.65. Bundle pre-rendered PNG sprites locally.`

---

### GDD-11 [MỚI] - 7. Prompt Mẫu (Copy-Paste V2): Câu lệnh Prompt chuẩn cho Google AI Studio (Bản cập nhật V2)
**Mô tả:** Build a 2D educational Android game in Kotlin & Jetpack Compose (Portrait mode) called 'Knowledge Tree' (Cây Tri Thức) for kids aged 2-5. Zero-text UI. Bottom 1/3 is a flat green meadow, top 2/3 is sky. Top-left UI: Avatar button, Day/Night slider, Weather (Sun/Rain) slider (auto-reverts in 15 mins). Top-right: Analog clock, Settings gear. Bottom-right: Wooden Chest and Creature Journal book.
Core Mechanics:
1. Onboarding: Tap 4 insects -> Bird eats them & drops seed -> 5s rain -> Sapling grows.
2. Number Physics & Ascending Absorption: Swatting bugs or pushing caterpillars off the tree drops Numbers onto the grass. Kids must drag numbers into the Tree in strict ascending order (smallest to largest) to boost tree growth speed. If a number is dragged out of order, the tree plays a 'half-absorb' animation and spits it out with 2D bounce physics (bouncing several times on the ground before stopping).
3. Frog Reflex Mini-game: 1 or more Frogs (Small and Large) appear and target bugs with a visual warning indicator. Small frogs wait 1.0s (configurable) after warning before shooting their tongue; Large frogs wait <= 0.5s (configurable). Players must tap the targeted bug before the frog eats it. If Player catches more bugs than the Frogs, reward a bonus sequence of numbers to drag into the tree.
4. Audio & Sensors: Shaking phone (Accelerometer) drops ripe fruits/leaves. Creature Journal uses Android Vietnamese TTS and Speech-to-Text with fuzzy matching (65% threshold).

**Prompt Code:** `Dán trực tiếp đoạn Prompt V2 này vào Build Mode (Android) trên Google AI Studio để tạo đầy đủ cả cơ chế vật lý nảy số và mini-game thi bắt bọ với ếch.`

---

## 2. THỐNG KÊ ĐỘNG THỰC VẬT

| Mã loài | Nhóm | Tên sinh vật | Tên Tiếng Anh | Vị trí xuất hiện | Đặc điểm | Âm thanh | Keyword | Vai trò |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| FL-01 [CẬP NHẬT] | Thực vật | Cây Tri Thức | Knowledge Tree | Trung tâm thảm cỏ (Mọc lên từ hạt giống sau mưa 5s) | 4 giai đoạn tiến hóa. Có miệng hút vô hình ở thân/gốc: Hấp thụ số theo thứ tự Nhỏ -> Lớn; nếu kéo sai thứ tự sẽ hút nửa vời rồi bắn ngược số ra đất. | Tiếng hút 'vù', tiếng nuốt 'ực' (đúng) hoặc tiếng bật 'boing' (sai) | cây, cái cây, cây tri thức, mầm cây | Nhận chuỗi số tăng dần để tăng tốc độ sinh trưởng & cộng XP tổng. |
| FL-02 | Thực vật | Thảm cỏ & Rừng cây | Meadow & Distant Forest | Nền đất phẳng 1/3 dưới màn hình (Collider mặt đất vật lý) và rừng mờ phía xa | Mặt cỏ phẳng có thuộc tính vật lý (Ground Collider, hệ số nảy Restitution ~ 0.6) để các con số rơi xuống nảy tưng tưng vài cái rồi dừng. | Tiếng gió thổi rì rào êm dịu | cỏ, bãi cỏ, rừng cây | Làm mặt phẳng vật lý hứng các con số, chữ cái rơi xuống và nơi ếch ngồi. |
| FL-03 | Thực vật | Cây Bổ Trợ / Cây Leo | Support Vine / Helper Plant | Mọc cạnh Cây Tri Thức từ hạt chim để lại (sau khi bắt 10 côn trùng) | Dây leo xanh có hoa nhỏ, tồn tại trong thời gian giới hạn (3-5 phút) | Tiếng mầm mọc 'boong' vui nhộn | cây leo, dây leo, hoa | Bảo vệ Cây Tri Thức khỏi bọ phá hoại, hỗ trợ giữ số không bị trôi. |
| FL-04 | Thực vật | Nấm Tri Thức | Knowledge Mushroom | Mọc dưới gốc cây sau khi kéo thanh thời tiết sang Trời mưa | Nấm mũ đỏ chấm trắng xinh xắn, nhún nhảy đàn hồi khi chạm vào | Tiếng 'bụp' nhẹ khi bung bào tử | cây nấm, nấm, nấm đỏ | Phát tán bào tử mang theo các con số 1-5 rơi xuống cỏ. |
| IN-01 | Côn trùng / Bọ | Bướm sặc sỡ | Butterfly | Bay quanh tán cây khi Cây Tri Thức ra hoa (Ban ngày, nắng ráo) | Cánh nhiều màu sắc vỗ nhẹ nhàng, bay lượn hình sin | Tiếng vỗ cánh lấp lánh (Sparkle SFX) | con bướm, bướm, bươm bướm | Dạy bé nhận biết màu sắc và rơi chữ cái khi chạm. |
| IN-02 | Côn trùng / Bọ | Ong mật | Honey Bee | Bay quanh hoa trên Cây Tri Thức vào buổi sáng | Thân tròn sọc vàng đen, bay tại chỗ hút mật hoa | Tiếng kêu 'vo ve, vù vù' | con ong, ong, ong mật, vo ve | Thụ phấn cho hoa kết quả, chạm vào rơi chữ O, Ô, Ơ. |
| IN-03 | Côn trùng / Bọ | Bọ rùa | Ladybug | Bò trên lá cây hoặc thảm cỏ | Hình tròn màu đỏ có các chấm đen trên lưng (dùng để đếm chấm) | Tiếng bước chân lạch cạch nhỏ vui tai | bọ rùa, con bọ, bọ cánh cứng | Đập/chạm vào sẽ nhảy ra Con số tương ứng với số chấm trên lưng rơi xuống đất. |
| IN-04 | Côn trùng / Bọ | Đom đóm | Firefly | Xuất hiện khi kéo thanh thời gian sang Ban đêm | Bụng phát sáng màu vàng xanh lập lòe trong bóng tối | Âm thanh chuông gió lung linh | đom đóm, con đom đóm | Chạm vào làm rơi các con số phát sáng xuống thảm cỏ ban đêm. |
| IN-05 | Côn trùng / Bọ | Chuồn chuồn | Dragonfly | Bay lượn trên thảm cỏ (đặc biệt trước khi trời mưa) | Cánh mỏng trong suốt, bay nhanh rồi đậu trên ngọn cỏ | Tiếng cánh đập 'rè rè' nhẹ | chuồn chuồn, con chuồn chuồn | Mục tiêu ưa thích trong phần thi bắt bọ với Ếch. |
| IN-06 [CẬP NHẬT] | Côn trùng / Bọ | Sâu bướm / Bọ ăn lá | Caterpillar / Pest Bug | Bò từ thảm cỏ lên thân cây hoặc bay quanh cây | Thân mềm màu xanh lá; là mục tiêu bị người chơi đẩy/đập hoặc bị Ếch nhắm đớp mồi. | Tiếng nhai 'nhóp nhép' & tiếng 'bóc' khi bị búng đi | con sâu, sâu, sâu róm, sâu bướm, con bọ | Khi bị bé đập/đẩy khỏi cây sẽ VĂNG RA SỐ rơi xuống đất để bé kéo vào cây. |
| IN-07 | Côn trùng / Bọ | Đàn kiến | Ants | Bò thành hàng dưới gốc cây và rễ cây | Kiến nhỏ màu nâu đỏ đi nối đuôi nhau tha mồi/chữ cái | Tiếng hành quân nhộn nhịp | con kiến, kiến, đàn kiến | Dạy đếm theo hàng và khiêng chữ cái về gốc cây. |
| BD-01 | Loài chim | Chim sẻ đồng | Sparrow | Bay trên bầu trời, sà xuống khi có đủ 4 hoặc 10 côn trùng | Chim nhỏ màu nâu thân thiện, nhảy lò cò trên thảm cỏ | Tiếng hót 'chíp chíp, ríu rít' | con chim, chim sẻ, chim, chíp chíp | Gieo hạt giống Cây Tri Thức (mốc 4 bọ) và Cây Bổ Trợ (mốc 10 bọ). |
| BD-02 | Loài chim | Chim gõ kiến | Woodpecker | Đậu trên thân Cây Tri Thức khi cây đạt cấp Trưởng thành | Mỏ dài, chỏm đầu đỏ, gõ nhịp nhàng vào thân cây bắt sâu | Tiếng gõ 'cốc cốc cốc' theo nhịp đếm | gõ kiến, chim gõ kiến, cốc cốc | Gõ vào hốc cây làm văng chữ cái và con số ẩn trong thân cây xuống đất. |
| BD-03 | Loài chim | Cú mèo | Owl | Đậu trên cành cao khi thanh kéo chuyển sang Ban đêm | Mắt to tròn chớp mắt, xoay đầu 180 độ ngộ nghĩnh | Tiếng kêu 'cú cú, hu hu' trầm ấm | con cú, cú mèo, chim cú | Dạy khái niệm động vật thức đêm, đọc chữ C, U. |
| BD-04 | Loài chim | Chim vẹt | Parrot | Đậu trên tán cây cổ thụ | Bộ lông rực rỡ nhiều màu (đỏ, xanh, vàng), biết nhại giọng | Tiếng vẹt nói 'Xin chào!' và đọc theo bé | con vẹt, chim vẹt, vẹt | Khuyến khích bé tập nói và nhại lại phát âm. |
| RP-01A [MỚI] | Bò sát / Lưỡng cư | Ếch xanh cỡ nhỏ (Ếch con) | Small Green Frog | Nhảy ra thảm cỏ (có thể xuất hiện 1 hoặc nhiều con cùng lúc) | Kích thước nhỏ, mắt lồi. Khi nhắm trúng bọ sẽ phát cảnh báo, mất 1.0 GIÂY (biến điều chỉnh được) để phóng lưỡi đớp mồi. | Tiếng kêu 'ộp ộp' thanh cao + tiếng phóng lưỡi 'chách' | con ếch, ếch nhỏ, ếch con, ếch xanh, con ết | Đối thủ cấp độ Dễ trong Mini-game Thi diệt bọ (cho bé 1.0s để đập bọ trước). |
| RP-01B [MỚI] | Bò sát / Lưỡng cư | Ếch xanh cỡ đại (Ếch cụ) | Large Green Frog | Xuất hiện xen kẽ cùng Ếch nhỏ trên thảm cỏ để tăng độ kịch tính | Thân hình to béo, bụng phệ. Phản xạ cực nhanh: Chỉ mất <= 0.5 GIÂY (biến điều chỉnh được) kể từ khi hiện cảnh báo để phóng lưỡi đớp mất bọ. | Tiếng kêu 'ỘP! ỘP!' trầm vang + tiếng lưỡi quất nhanh | con ếch, ếch to, ếch bự, ếch cụ | Đối thủ cấp độ Khó trong Mini-game Thi diệt bọ (đòi hỏi bé phản xạ nhanh < 0.5s). |
| RP-02 | Bò sát / Lưỡng cư | Ốc sên | Snail | Bò chậm rãi trên bãi cỏ ẩm ướt sau cơn mưa | Có vỏ xoắn ốc trên lưng, hai râu nhỏ thụt vào khi chạm | Tiếng trượt nhẹ và tiếng 'út ít' khi rụt đầu | ốc sên, con ốc, ốc | Bò để lại vệt nước lấp lánh hình chữ cái trên cỏ để bé vuốt theo. |
| RP-03 | Bò sát / Lưỡng cư | Rùa cạn | Tortoise | Đi bộ chậm rãi ngang qua thảm cỏ phía dưới | Mai rùa có các ô lục giác, hiền lành, rụt đầu vào mai khi chạm | Tiếng bước chân chậm rãi, chắc chắn | con rùa, rùa, rùa bò | Mang các chữ cái hoặc con số trên lưng mai rùa. |
| RP-04 | Bò sát / Lưỡng cư | Tắc kè hoa | Chameleon | Bám trên nhánh Cây Tri Thức | Đuôi cuộn tròn, đổi màu da (Đỏ, Vàng, Xanh, Tím) mỗi lần bé chạm | Tiếng 'búng' lưỡi bắt côn trùng | tắc kè, con tắc kè, thằn lằn | Trò chơi học tên các màu sắc trực quan. |
| MM-01 | Động vật có vú | Sóc nâu | Squirrel | Chạy dọc thân cây và nhảy trên tán cây khi cây có quả/hạt | Đuôi bông xù to, hai tay ôm hạt dẻ gặm liên tục | Tiếng kêu 'chít chít' và tiếng gặm hạt | con sóc, sóc, sóc nâu | Thu hoạch quả tri thức và làm rơi hạt dẻ chứa chữ cái. |
| MM-02 | Động vật có vú | Mèo con | Kitten | Đi dạo qua thảm cỏ hoặc nằm sưởi nắng dưới gốc cây | Bộ lông mềm mại, dụi đầu và cuộn tròn khi bé vuốt ve | Tiếng kêu 'meo meo' và tiếng gừ gừ | con mèo, mèo, meo meo, mèo con | Động vật thân thuộc, dễ phát âm nhất cho bé 2 tuổi. |
| MM-03 | Động vật có vú | Cún con | Puppy | Chạy nhảy vui vẻ trên thảm cỏ, đuổi theo bướm | Vẫy đuôi tít mù, tai cụp dễ thương, sủa vui mừng khi chạm | Tiếng sủa 'gâu gâu' | con chó, chó, cún, cún con, gâu gâu | Tạo không khí sôi động, sủa báo hiệu khi có bọ xuất hiện. |
| MM-04 | Động vật có vú | Thỏ trắng | White Rabbit | Nhảy tưng tưng từ bụi cỏ bên cạnh ra gốc cây | Tai dài trắng muốt, thích ăn cỏ non và củ cà rốt | Tiếng nhảy 'bịch bịch' nhẹ và nhai cỏ | con thỏ, thỏ, thỏ trắng | Học đếm bước nhảy và nhận biết bộ phận (tai dài). |
| MM-05 | Động vật có vú | Chuột đồng | Field Mouse | Thò đầu ra từ hang nhỏ dưới rễ Cây Tri Thức | Nhỏ nhắn, râu dài, chạy thoăn thoắt nhặt hạt rơi | Tiếng kêu 'chít chít' nhỏ xíu | con chuột, chuột, chít chít | Trò chơi ú òa (Peek-a-boo) rèn phản xạ tinh mắt cho bé. |


## 3. TƯƠNG TÁC ĐỘNG THỰC VẬT VỚI NHAU

### ECO-01: Gieo mầm Cây Tri Thức (Khởi đầu)
- **Thực thể tương tác:** 4 Côn trùng bay  &  Chim sẻ đồng + Mưa nhỏ
- **Điều kiện:** Khi có đủ 4 con côn trùng bay tụ tập gần thảm cỏ trống ban đầu.
- **Hoạt cảnh & Vật lý:** Chim sẻ từ trên trời sà xuống ăn hết 4 côn trùng, ị 1 bãi phân có hạt giống rồi bay đi. Ngay sau đó trời mưa nhỏ 5 giây.
- **Kết quả:** Hạt giống nảy mầm thành Cây Tri Thức cấp 1 (Mầm non).
- **Giáo dục:** Dạy bé quy luật phát tán hạt giống tự nhiên của loài chim và vai trò của nước mưa.

### ECO-02: Triệu hồi Cây Bổ Trợ (Chuỗi 10)
- **Thực thể tương tác:** 10 Côn trùng gây hại  &  Chim sẻ đồng + Cây Bổ Trợ
- **Điều kiện:** Khi người chơi gom/bắt đủ 10 con côn trùng gây hại quanh bãi cỏ.
- **Hoạt cảnh & Vật lý:** Một đàn chim nhỏ sà xuống nhận/ăn côn trùng và thả lại hạt giống đặc biệt xuống cạnh gốc cây chính.
- **Kết quả:** Mọc lên Cây Leo / Cây Bổ Trợ có thời hạn tồn tại, tự động xua bọ ăn lá.
- **Giáo dục:** Học đếm đến 10 và hiểu về thiên địch tự nhiên.

### ECO-03 [CẬP NHẬT]: Sâu phá cây & Văng số rơi đất
- **Thực thể tương tác:** Sâu bướm / Bọ ăn lá  &  Cây Tri Thức + Mặt đất cỏ
- **Điều kiện:** Khi Sâu/Bọ bò lên thân cây hoặc bay quanh Cây Tri Thức và bị tác động đẩy ra.
- **Hoạt cảnh & Vật lý:** Khi Sâu/Bọ bị đẩy hoặc đập khỏi cây, từ vị trí con sâu sẽ văng ra một Con số theo quỹ đạo parabol rơi xuống nằm trên thảm cỏ.
- **Kết quả:** Con số nằm chờ trên thảm cỏ để người chơi kéo vào cây theo thứ tự.
- **Giáo dục:** Biến hành động bảo vệ cây thành nguyên liệu toán học trực quan trên màn hình.

### ECO-04 [MỚI]: Cây hấp thụ Số hoặc Đẩy bật Vật lý
- **Thực thể tương tác:** Cây Tri Thức  &  Các Con số rơi trên thảm cỏ
- **Điều kiện:** Khi một Con số được đưa lại gần vùng hấp thụ (Collider) của Cây Tri Thức.
- **Hoạt cảnh & Vật lý:** - Nếu Số đó là SỐ NHỎ NHẤT hiện có trên mặt đất (đúng thứ tự Nhỏ -> Lớn): Cây mở luồng sáng hút gọn con số vào thân, lá cây rung lên xanh tươi.
- Nếu Số đó LỚN HƠN một số khác đang còn trên đất (sai thứ tự): Cây thực hiện hoạt ảnh 'hút nửa vời' (hút vào một nửa rồi nghẹn/khựng lại), sau đó bắn ngược con số văng ra xa. Con số rơi chạm thảm cỏ và NẢY BẬT LÊN 3-4 CÁI (mô phỏng trọng lực & độ đàn hồi) rồi mới nằm yên.
- **Kết quả:** - Đúng thứ tự: Tăng tốc độ lớn của cây (Growth Speed Buff) + cộng XP.
- Sai thứ tự: Số vẫn nằm lại trên đất để bé tìm số nhỏ hơn kéo vào trước.
- **Giáo dục:** Giúp bé tự hiểu quy luật thứ tự số từ nhỏ đến lớn qua phản hồi vật lý hài hước mà không cần chữ báo lỗi.

### ECO-05 [MỚI]: Đàn Ếch săn mồi & Cảnh báo đớp bọ
- **Thực thể tương tác:** Ếch nhỏ (1.0s) & Ếch to (<=0.5s)  &  Côn trùng / Bọ trong khung hình
- **Điều kiện:** Khi có 1 hoặc nhiều con Ếch (cả Ếch nhỏ và Ếch to) cùng xuất hiện với đàn Côn trùng/Bọ.
- **Hoạt cảnh & Vật lý:** Mỗi con Ếch sẽ xoay mắt nhắm vào 1 con bọ gần nhất -> Con bọ đó hiện vòng tròn/chấm than CẢNH BÁO bị khóa mục tiêu:
- Với Ếch nhỏ: Đếm ngược đúng 1.0 giây từ lúc cảnh báo -> phóng lưỡi dài đớp gọn con bọ.
- Với Ếch to: Đếm ngược cực nhanh <= 0.5 giây từ lúc cảnh báo -> phóng lưỡi đớp mất con bọ.
(Nếu bọ bị người chơi đập trước khi hết giờ, lưỡi ếch sẽ phóng hụt vào khoảng không).
- **Kết quả:** - Nếu Ếch đớp trúng: Bọ biến mất vào bụng ếch (Người chơi mất lượt ăn số của con bọ đó, cộng 1 điểm cho phe Ếch).
- Kết thúc đợt: So sánh tổng số bọ Bé đập vs Ếch ăn.
- **Giáo dục:** Tạo áp lực thời gian vui nhộn, rèn phản xạ mắt - tay và phân biệt kích thước (Ếch to nhanh hơn Ếch nhỏ).

### ECO-06: Bác sĩ rừng xanh
- **Thực thể tương tác:** Chim gõ kiến  &  Cây Tri Thức + Sâu ẩn trong thân
- **Điều kiện:** Cây Tri Thức đạt cấp Trưởng thành và Chim gõ kiến bay đến đậu vào thân cây.
- **Hoạt cảnh & Vật lý:** Chim gõ kiến gõ mỏ 'cốc, cốc, cốc' vào thân cây, gắp ra chú sâu nhỏ và làm văng các chữ cái/con số ẩn trong hốc cây rơi xuống đất.
- **Kết quả:** Cây Tri Thức phát sáng vui vẻ, rơi ra 3 con số/chữ cái liên tiếp theo nhịp gõ.
- **Giáo dục:** Dạy bé về tập tính kiếm ăn của chim gõ kiến (bác sĩ của cây).

### ECO-07: Thụ phấn kết trái
- **Thực thể tương tác:** Ong mật & Bướm  &  Hoa trên Cây Tri Thức
- **Điều kiện:** Khi Cây Tri Thức nở hoa vào buổi sáng nắng ráo và có Ong/Bướm bay vào khung hình.
- **Hoạt cảnh & Vật lý:** Ong và Bướm bay đến đậu lên các bông hoa, phấn hoa lấp lánh bay ra.
- **Kết quả:** Bông hoa được thụ phấn sẽ nhanh chóng kết thành Quả Tri Thức (Táo đỏ) chứa chữ cái bên trong.
- **Giáo dục:** Mô phỏng nguyên lý thụ phấn hoa để kết trái trong tự nhiên.

### ECO-08: Trú mưa & Cộng hưởng Nấm
- **Thực thể tương tác:** Ếch xanh & Ốc sên  &  Cây Tri Thức / Lá khoai + Nấm
- **Điều kiện:** Khi thanh thời tiết kéo sang Trời mưa, Ếch và Ốc sên cùng xuất hiện.
- **Hoạt cảnh & Vật lý:** Ếch nhảy lên chiếc lá to che mưa, Ốc sên bò chậm rãi tới cạnh Nấm Tri Tri Thức vừa nhú lên sau mưa.
- **Kết quả:** Khi Ếch kêu cạnh Nấm, Nấm sẽ bung bào tử làm rơi dãy số xuống cỏ.
- **Giáo dục:** Quan sát tập tính loài lưỡng cư ưa ẩm ướt và hiện tượng nấm mọc sau mưa.

### ECO-09: Vũ điệu ánh sáng ban đêm
- **Thực thể tương tác:** Đom đóm  &  Cây Tri Thức + Cú mèo
- **Điều kiện:** Khi thanh thời gian kéo sang Ban đêm, Cú mèo đậu trên cành và Đom đóm bay ra.
- **Hoạt cảnh & Vật lý:** Đàn đom đóm bay vòng quanh thắp sáng tán Cây Tri Thức trong đêm tối, Cú mèo chớp mắt nhìn theo từng đốm sáng.
- **Kết quả:** Mỗi chú đom đóm xếp thành hình chữ cái hoặc con số phát sáng.
- **Giáo dục:** Giúp bé làm quen với hệ sinh thái ban đêm một cách ấm áp.

### ECO-10: Sóc thu hoạch hạt & Ngụy trang Tắc kè
- **Thực thể tương tác:** Sóc nâu / Tắc kè hoa  &  Quả/Hạt & Thân Cây Tri Thức
- **Điều kiện:** Khi Cây Tri Thức có quả chín rụng hoặc Tắc kè bò qua các vùng màu khác nhau.
- **Hoạt cảnh & Vật lý:** Sóc nhặt hạt dẻ làm rơi chữ cái; Tắc kè đổi màu da trùng với màu lá xanh, thân nâu hoặc quả đỏ.
- **Kết quả:** Rơi chữ cái S, O, C và phát âm tên các màu sắc.
- **Giáo dục:** Dạy tập tính tích trữ thức ăn của sóc và nguyên lý ngụy trang sinh học.


## 4. TƯƠNG TÁC NGƯỜI CHƠI & CẢM BIẾN

| Mã | Đối tượng | Thao tác (Input) | Phản hồi Hình ảnh & Vật lý | Phản hồi Âm thanh | Phần thưởng | Giáo dục |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ACT-01 | Nút Play hình tròn (có tam giác bên trong) | Chạm 1 lần (Tap) | Nút Play phóng to nhẹ rồi mờ dần, camera chuyển cảnh mượt mà hạ từ bầu trời xanh xuống thảm cỏ. | Nhạc hiệu vui tươi mở màn + tiếng gió thổi nhẹ. | Bắt đầu vào giao diện chơi và học chính. | Làm quen với biểu tượng Play tiêu chuẩn mà không cần chữ. |
| ACT-02 | 4 Côn trùng bay ban đầu | Chạm (Tap) vào từng con côn trùng (1 đến 4) | Côn trùng bay lượn quanh đám cỏ sát mặt đất. Đủ 4 con sẽ gọi Chim sẻ bay xuống ăn và gieo hạt. | Giọng đọc TTS đếm to: 'Một, Hai, Ba, Bốn!' kèm tiếng vỗ cánh. | Chim để lại hạt giống, mưa 5s mọc ra Cây Tri Thức. | Học đếm số lượng cơ bản từ 1 đến 4 và quan hệ nhân quả. |
| ACT-03 [CẬP NHẬT] | Côn trùng gây hại / Sâu bò trên cây | Chạm đập (Tap) côn trùng hoặc Vuốt đẩy (Swipe) sâu khỏi cây | Con bọ/sâu văng ra và NHẢY RA MỘT CON SỐ rơi theo đường cong trọng lực xuống nằm trên thảm cỏ (chưa cộng điểm ngay). | Tiếng 'Bốp/Boing' vui tai + TTS đọc vang tên con số vừa rơi xuống đất. | Tạo ra các con số rải rác trên mặt đất làm nguyên liệu nuôi cây; đủ 10 bọ gọi thêm Chim thả hạt Cây Bổ Trợ. | Tách bước 'Thu hoạch số' và 'Nuôi cây' để bé chủ động quan sát mặt số. |
| ACT-04 [MỚI] | Các Con số đang nằm trên mặt đất & Cây Tri Thức | Kéo thả (Drag & Drop) từng con số trên đất vào thân Cây Tri Thức theo thứ tự TỪ NHỎ ĐẾN LỚN | - Kéo ĐÚNG thứ tự (số nhỏ nhất hiện có trên đất): Cây mở vòng sáng hút mượt con số vào thân, tán cây nảy nhẹ lớn nhanh hơn.
- Kéo SAI thứ tự (vẫn còn số nhỏ hơn trên cỏ): Cây thực hiện hoạt ảnh 'HÚT NỬA VỜI' (hút vào nửa chừng rồi khựng lại, lắc nhẹ) và ĐẨY BẬT con số văng ra, rơi xuống mặt đất NẢY TƯNG TƯNG 3-4 NHỊP (vật lý đàn hồi) rồi mới nằm im. | - Đúng: Tiếng hút 'Vù... Tưng!' + TTS khen và đọc số.
- Sai: Tiếng 'Ực... Boing! Boing! Boing!' vui nhộn theo nhịp nảy trên cỏ. | - Đúng: Tăng tốc độ tăng trưởng của cây (Growth Speed) + tăng XP.
- Sai: Không bị phạt điểm, số nảy ra đất để bé thử lại với số nhỏ hơn. | Học tư duy sắp xếp dãy số tăng dần (Ascending Order) kết hợp trải nghiệm vật lý đàn hồi trực quan. |
| ACT-05 [MỚI] | Đàn Ếch (To/Nhỏ) & Côn trùng bị nhắm mục tiêu | Phản xạ Chạm nhanh (Speed Tap) vào con bọ vừa hiện cảnh báo bị Ếch nhắm trước khi Ếch phóng lưỡi | - Khi Ếch nhắm mồi, một vòng tâm ngắm/cảnh báo nhấp nháy trên con bọ.
- Nếu bé chạm kịp (< 1.0s với Ếch nhỏ, < 0.5s với Ếch to): Bọ bị bé đập văng ra số, lưỡi ếch phóng ra sau bị hụt trông rất ngố.
- Nếu bé chạm chậm: Lưỡi ếch phóng ra cuốn mất con bọ vào miệng ếch nhai nhóp nhép. | Tiếng cảnh báo 'Ting!' -> Tiếng bé đập 'Bốp!' (thắng) hoặc tiếng lưỡi ếch 'Chách! Ộp!' (ếch ăn mất). Cuối màn có tiếng reo hò nếu bé thắng. | Nếu số lượng bọ bé bắt được > số lượng đàn ếch ăn: Thưởng nguyên 1 DÃY SỐ rơi xuống đất để bé kéo vào cây tăng mạnh kinh nghiệm. | Luyện phản xạ tay - mắt tốc độ cao, tính cạnh tranh vui vẻ và phần thưởng chuỗi số. |
| ACT-06 | Cây Tri Thức (Khi đã lớn, có lá vàng hoặc quả chín) | Lắc nhẹ điện thoại / máy tính bảng (Accelerometer Sensor) | Tán cây rung rinh, lá cây bay lả tả theo gió và các Quả Tri Thức chín đỏ rụng xuống thảm cỏ, nảy nhẹ. | Tiếng lá xào xạc mạnh + tiếng quả rơi 'bụp, bụp' xuống cỏ. | Quả tách ra thành các Chữ cái, Con số hoặc Hạt giống hiếm để bé nhặt. | Vận động thể chất kết hợp tương tác vật lý trên thiết bị di động. |
| ACT-07 | Chữ cái / Hạt giống lưu trong Rương gỗ | Chạm mở Rương gỗ -> Kéo thả (Drag & Drop) chữ cái/hạt giống ra bãi cỏ | Rương gỗ mở nắp phát sáng, khi kéo bộ chữ cái thả ra cỏ sẽ hóa thành con vật tương ứng. | TTS đánh vần/đọc tên vật phẩm + tiếng nhạc biến hình kỳ diệu. | Gọi thú ra sinh sống trên cây, giúp cây tăng trưởng nhanh và mở khóa tương tác mới. | Hiểu giá trị sử dụng của phần thưởng chữ cái thu thập được. |
| ACT-08 | Sổ tay sinh vật (Góc dưới phải) & Nút Micro | Chạm mở Sổ tay -> Chạm vào thẻ con vật -> Bé nói tên con vật vào Micro | Hiển thị sóng âm lấp lánh khi bé nói. Nếu đúng/gần đúng (Fuzzy Match >= 65%), thẻ bài sáng rực và đóng dấu sao. | Phát tiếng kêu thật của con vật -> Thu âm giọng bé -> Phát tiếng vỗ tay khen ngợi 'Giỏi quá!'. | Mở khóa hoàn chỉnh thông tin sinh vật trong Sổ tay và thưởng XP lớn cho cây. | Luyện phát âm, tập nói tiếng Việt (chấp nhận cả giọng ngọng của bé 2-4 tuổi). |
| ACT-09 | Thanh kéo Ngày/Đêm & Thanh kéo Thời tiết (Góc trên trái) | Kéo thanh trượt (Slider Drag) | Chuyển nền trời Sáng/Tối kèm kim đồng hồ quay; hoặc kéo mây đen đổ mưa rào nhẹ. Tự động hồi về Sáng/Nắng sau 15 phút. | Nhạc nền và âm thanh môi trường thay đổi tương ứng (tiếng mưa rơi, tiếng dế kêu). | Kích hoạt các loài sinh vật theo điều kiện (Ếch, Ốc sên, Nấm khi mưa; Đom đóm, Cú mèo ban đêm). | Nhận thức khái niệm thời gian, đồng hồ và hiện tượng thời tiết. |
| ACT-10 [ĐỀ XUẤT CHỮ 1] | Mạng nhện đàn hồi & Giọt sương chữ cái | Kéo căng sợi tơ nhện xuống như ná cao su (Slingshot Drag) rồi thả tay | Mạng nhện có độ đàn hồi vật lý: khi bé kéo giọt sương chứa chữ cái xuống và buông tay, mạng nhện búng giọt sương bay vút lên tán Cây Tri Thức rồi nổ tung thành Chữ cái phát sáng. | Tiếng dây căng 'rẹt rẹt' -> Tiếng búng 'Pưng!' -> TTS đọc to Chữ cái vừa bung ra. | Cây hấp thụ giọt sương chữ cái và lưu chữ vào Rương gỗ. | Tương tác vật lý đàn hồi (Slingshot) cực kỳ cuốn hút với trẻ thích nguyên lý cơ học. |
| ACT-11 [ĐỀ XUẤT CHỮ 2] | Hoa Bồ công anh & Cảm biến Thổi gió (Micro) | Bé thổi hơi 'Phù!' vào Micro điện thoại (hoặc vuốt gió qua bông hoa) | Cảm biến thu độ lớn luồng hơi thổi vào mic -> Các cánh dù hoa Bồ công anh mang theo Chữ cái bay bồng bềnh lên bầu trời. Bé chạm vào cánh dù để thu thập chữ. | Tiếng gió thổi rì rào + tiếng chuông gió ngân vang + TTS phát âm chữ cái. | Biến hơi thở thật của bé thành gió trong game để giải phóng các chữ cái. | Kết hợp bài tập hơi thở (tốt cho phát âm) với hiệu ứng vật lý bay lơ lửng. |
| ACT-12 [ĐỀ XUẤT CHỮ 3] | Ốc sên bò để lại vệt chữ cái (Tracing) | Bé dùng ngón tay miết dọc theo vệt nước lấp lánh (Trace) mà Ốc sên vừa bò qua | Sau cơn mưa, Ốc sên bò theo hình chữ cái (O, C, S, U, A...). Khi bé miết ngón tay đi theo vệt sáng đó, nét vẽ hóa thành Chữ cái 2D nảy lên khỏi mặt cỏ. | Âm thanh lấp lánh chạy theo ngón tay bé + TTS đọc vang tên chữ cái khi hoàn tất nét. | Nhận Chữ cái vào Rương gỗ + thưởng XP cho Cây Tri Thức. | Giúp bé làm quen với hình dáng và nét viết chữ cái một cách tự nhiên, không gò bó. |