# Macrorify Clone — Phase 1–6 Scaffold

## สถานะ
โค้ดชุดนี้ครอบคลุมขั้นตอนที่ 1–6 จาก 12 ขั้นตอนที่วางไว้:

| # | Phase | สถานะ |
|---|-------|--------|
| 1 | ตั้งโปรเจกต์ Kotlin | ✅ |
| 2 | AccessibilityService + dispatch gesture | ✅ |
| 3 | Gesture dispatcher (tap/swipe/long-press/multi-finger) | ✅ |
| 4 | Floating overlay control | ✅ |
| 5 | Macro data model + JSON | ✅ |
| 6 | Macro player engine (loop/pause/stop) | ✅ |
| 7 | Record mode (touch capture) | ⬜ ยังไม่เริ่ม — ต้องใช้ transparent overlay ดัก MotionEvent |
| 8 | MediaProjection screen capture | ⬜ |
| 9 | OpenCV Image Detection | ⬜ |
| 10 | ML Kit OCR | ⬜ |
| 11 | EMScript DSL (ANTLR) | ⬜ |
| 12 | Macro Store backend | ⬜ |

## วิธี build และทดสอบจริง
โค้ดนี้เขียนให้ syntactically ถูกต้องตาม Android/Kotlin API แต่**ยังไม่ได้ compile หรือรันบนอุปกรณ์จริง**
เพราะ sandbox ที่ใช้เขียนโค้ดนี้ไม่มี Android SDK / Google Maven repository ให้เข้าถึง ขั้นตอนต่อจากนี้ต้องทำบนเครื่องคุณเอง:

1. เปิด Android Studio (Hedgehog ขึ้นไป) → Open โฟลเดอร์นี้
2. รอ Gradle sync (ครั้งแรกจะโหลด androidx + kotlinx-coroutines จาก Google Maven / Maven Central)
3. รันบน**อุปกรณ์จริง** ไม่ใช่ emulator ล้วนๆ เพราะ Accessibility gesture dispatch บาง OEM (โดยเฉพาะ MIUI/ColorOS) มีพฤติกรรมต่างจาก AOSP บน emulator
4. เปิดแอป → กด "1. เปิด Accessibility Service" → เปิดใน Settings ที่จะเด้งไป
5. กด "2. อนุญาต Overlay"
6. กด "3. เริ่มปุ่มลอย" → จะเห็นปุ่มลอย ▶ ⏸ ⏹ มุมบนซ้าย
7. กด ▶ → จะทดสอบ `Macro.sample()` ซึ่งแตะ (500,800) แล้ว (500,1200) วนซ้ำ 3 รอบ — **ปรับพิกัดใน `Macro.kt` ให้ตรงกับความละเอียดหน้าจอจริงของคุณก่อนทดสอบ** (ใช้ `adb shell wm size` เช็คได้)

## จุดที่ควรรู้ก่อนต่อยอด Phase 7+
- **Phase 7 (Record)**: AccessibilityService มาตรฐานอ่าน raw touch coordinate ข้ามแอปไม่ได้โดยตรง (ข้อจำกัดด้านความเป็นส่วนตัวของ Android) ต้องใช้ transparent `TYPE_ACCESSIBILITY_OVERLAY` ดัก `MotionEvent` แล้ว pass-through เอง — เป็นจุดที่ Macrorify ตัวจริงก็ต้องแก้ปัญหานี้เหมือนกัน
- **Phase 8-9 (Image Detection)**: ต้องขอ `MediaProjection` permission ใหม่ทุกครั้งที่ process ถูก kill (ไม่ persist ข้าม reboot) ต้องออกแบบ UX รองรับกรณีนี้
- **Phase 11 (EMScript)**: แนะนำเริ่มจาก subset เล็กก่อน (variable, if-else, การเรียก action พื้นฐาน) แล้วค่อยขยาย ไม่ต้อง feature-complete ตั้งแต่รอบแรก

## Known limitation ของโค้ดชุดนี้
- `DoubleTap` ยิง 2 gesture แยกกันแทนที่จะเป็น native double-tap event เดียว — เพียงพอสำหรับ auto-clicker ทั่วไปแต่บางแอปที่เช็ค `MotionEvent` action พิเศษอาจไม่รับ
- ยังไม่มี persistent storage ของ macro list (แค่ `Macro.sample()` hardcode) — Phase 6.5 ที่แนะนำเพิ่มคือทำ Room database หรือเก็บเป็นไฟล์ JSON ใน internal storage ก่อนต่อ Macro Store จริงใน Phase 12
