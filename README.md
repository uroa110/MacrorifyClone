# Macrorify Clone — Full 12-Phase Build

แอป auto-clicker / macro maker บน Android รองรับ image detection, text recognition, และภาษาสคริปต์ของตัวเอง

## สถานะครบ 12 ขั้น

| # | Phase | ไฟล์หลัก | สถานะ |
|---|-------|---------|--------|
| 1 | โปรเจกต์ Kotlin | `build.gradle.kts` | ✅ |
| 2 | AccessibilityService | `service/ClickAccessibilityService.kt` | ✅ |
| 3 | Gesture dispatcher (10 นิ้ว) | `util/GestureBuilder.kt` | ✅ |
| 4 | Floating overlay | `service/OverlayService.kt` | ✅ |
| 5 | Macro model + JSON | `model/Macro.kt`, `model/MacroAction.kt` | ✅ |
| 6 | Player engine (loop/pause/stop) | `engine/MacroPlayer.kt` | ✅ |
| 7 | Record mode | `service/RecordService.kt` | ✅ |
| 8 | Screen capture | `service/ScreenCaptureService.kt` | ✅ |
| 9 | Image Detection (OpenCV) | `engine/ImageDetector.kt` | ✅ |
| 10 | Text Recognition (ML Kit) | `engine/TextDetector.kt` | ✅ |
| 11 | MacroScript (ภาษาสคริปต์) | `script/MacroScript.kt` | ✅ |
| 12 | Macro Store + local storage | `store/MacroStore.kt` | ✅ |

**เพิ่มเติม**: UI ครบชุด — Template crop (`ui/TemplateCropActivity.kt`), รายการ macro (`ui/MacroListActivity.kt`), script editor (`ui/ScriptEditorActivity.kt`)

## ⚠️ อ่านก่อน — ข้อจำกัดที่ต้องรู้

1. **โค้ดนี้ยังไม่เคย compile จริง** เขียนแบบ static review ให้ถูกตาม API แต่ CI (GitHub Actions) คือด่านพิสูจน์จริง คาดว่าอาจต้องแก้ error 1-2 รอบ
2. **ML Kit อ่านภาษาไทยไม่ได้** — model เป็น Latin script เท่านั้น ถ้าต้องการ OCR ไทยต้องเปลี่ยนไป Tesseract4Android + `tha.traineddata` (ยังไม่ทำในเวอร์ชันนี้)
3. **APK จะใหญ่มาก (~50-80 MB)** เพราะ OpenCV AAR มี native lib ทุก ABI (arm64, armeabi, x86, x86_64) รวม ~107 MB ก่อน strip — build แรกบน CI อาจใช้เวลา 8-12 นาที
4. **Image Detection ไม่มี auto-scaling** — template ต้อง crop จากจอความละเอียดเดียวกับตอนรัน ถ้าย้ายเครื่องต้อง crop ใหม่ (Macrorify ตัวจริงมี auto-scale ส่วนนี้เป็น known gap)
5. **Record mode มี delay** — ใช้ capture-then-inject pattern เพราะ Android ไม่ยอมให้ทั้งดักและ pass-through touch พร้อมกัน แอปเป้าหมายจะได้ touch หลังยกนิ้วเล็กน้อย

## วิธีใช้งานหลัง build เสร็จ

### ตั้งค่าเริ่มต้น (หน้าแอปหลัก ทำตามปุ่ม 1-4)
1. เปิด Accessibility Service
2. อนุญาต Overlay
3. เปิด Screen Capture (เฉพาะถ้าจะใช้ image/text detection) — จะเด้ง dialog ให้ยินยอม ต้องกดใหม่ทุกครั้งที่เปิดแอป
4. เริ่มปุ่มลอย

### ปุ่มลอย (6 ปุ่ม)
- `⠿` ลากย้ายตำแหน่ง
- `▶` เล่น active macro (ถ้าไม่มีจะเล่น sample)
- `⏸` พัก / `⏹` หยุด
- `⏺` เริ่มบันทึก macro ใหม่
- `📷` จับภาพหน้าจอไปครอปเป็น template

### สร้าง macro ได้ 3 วิธี
1. **บันทึก**: กด ⏺ → แตะใช้งานแอปเป้าหมาย → กด ⏹ หยุด (บันทึกอัตโนมัติ)
2. **Script**: หน้าแอปหลัก → 📝 Script Editor → เขียน MacroScript → บันทึก
3. **Store**: 📋 รายการ Macro → Store → ใส่ URL index.json → เลือกโหลด

### ตัวอย่าง MacroScript
```
var i = 0
while (i < 10) {
  if (clickImage("attack_btn")) {
    log("แตะที่ x=" + lastX + " y=" + lastY)
    wait(1000)
  } else {
    wait(2000)
  }
  i = i + 1
}
```
builtin: `tap(x,y)`, `longpress(x,y,ms)`, `swipe(x1,y1,x2,y2,ms)`, `wait(ms)`, `log(msg)`,
`findImage(name)`, `clickImage(name)`, `findText(str)`, `clickText(str)`, `random(a,b)`, `lastX`, `lastY`

## Macro Store — วิธี host เอง
วางไฟล์ในโฟลเดอร์ `store/` ของ repo นี้:
- `store/index.json`: `[{"name":"macro1","url":"https://raw.githubusercontent.com/uroa110/MacrorifyClone/main/store/macro1.json"}]`
- `store/macro1.json`: ไฟล์ export จาก macro (กด export ในแอป หรือก็อป JSON ตรงๆ)
แล้ว git push — ใช้ raw.githubusercontent.com เป็น CDN ฟรี ไม่ต้องรัน server

## ถ้า build fail
เข้า Actions → กดเข้า run แดง → job "build" → หา step แดง → ส่ง error มาแก้
ตัวที่มีโอกาส fail สูงสุด: OpenCV/ML Kit dependency resolve, หรือ Kotlin type inference บางจุด

## Changelog: bug ที่แก้ไปแล้ว (รอบตรวจสอบล่าสุด)
ตรวจโค้ดทั้ง 16 ไฟล์แบบ static + compile จริงด้วย kotlinc แยกทดสอบ MacroScript.kt (ผ่าน 100%) เจอและแก้:

| # | ปัญหา | ระดับ | วิธีแก้ |
|---|-------|-------|---------|
| 1 | `MacroScript.kt`: `s.then.forEach { exec(it) }` เรียก suspend function ใน non-suspend lambda → **compile error แน่นอน** | Critical | เปลี่ยนเป็น `for (st in s.then) exec(st)` |
| 2 | `GestureBuilder.kt`: annotate `@RequiresApi(N)`=24 แต่เรียก `getMaxStrokeCount()` ที่ต้อง API 26 → crash บน Android 7.x | Critical | ตั้ง `minSdk = 26` ทั้งโปรเจกต์ + ใช้ค่าคงที่ `MAX_FINGERS = 10` แทนเรียก API |
| 3 | `MacroPlayer.kt`: รัน OpenCV/OCR (งาน CPU หนัก, blocking) บน `Dispatchers.Default` | Medium | เปลี่ยนเป็น `Dispatchers.IO` |
| 4 | `ScreenCaptureService.kt`: `getParcelableExtra()` แบบเก่า อาจคืน `null` เงียบๆ บน API 33+ | Medium | เช็ค `Build.VERSION.SDK_INT` แล้วใช้ overload ที่รับ `Class<T>` บน API 33+ |
| 5 | `RecordService.kt`, `OverlayService.kt`: `setOnTouchListener` ไม่เรียก `performClick()` → accessibility lint warning | Low | เพิ่ม `v.performClick()` ใน `ACTION_UP` |

**หมายเหตุ**: เปลี่ยน minSdk จาก 24 → 26 หมายความว่าแอปนี้จะไม่รองรับ Android 7.0/7.1 อีกต่อไป (แต่ครอบคลุมอุปกรณ์ที่ใช้งานจริงเกือบทั้งหมดในปี 2026 อยู่แล้ว)
