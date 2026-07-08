# ทดสอบด้วยมือถือเครื่องเดียว (ไม่มีคอม)

## เส้นทาง A: GitHub Actions (แนะนำ)

### เตรียมครั้งเดียว
1. ติดตั้ง **Termux จาก F-Droid** (https://f-droid.org/packages/com.termux/)
2. ใน Termux:
   ```bash
   pkg update && pkg install git unzip -y
   ```
3. สร้าง Personal Access Token ใน GitHub (Settings → Developer settings → Tokens → classic, ติ๊ก scope `repo`) — ใช้แทนรหัสผ่านตอน push

### Push โปรเจกต์
```bash
cd ~
# ย้าย zip จาก Download เข้ามา (ครั้งแรกต้องรัน termux-setup-storage ก่อนเพื่อขอสิทธิ์)
termux-setup-storage
cp ~/storage/downloads/MacrorifyClone.zip .
unzip MacrorifyClone.zip && cd MacrorifyClone

git init -b main
git add .
git commit -m "Phase 1-6 scaffold"
# สร้าง repo เปล่าชื่อ MacrorifyClone บนเว็บ GitHub ก่อน แล้ว:
git remote add origin https://github.com/<username>/MacrorifyClone.git
git push -u origin main
# username = ชื่อ GitHub, password = ใส่ token ที่สร้างไว้
```

### ดาวน์โหลด APK
1. เปิด repo ในเบราว์เซอร์ → แท็บ **Actions** → รอ build เขียว (~3-5 นาที)
2. กดเข้า workflow run → ส่วน **Artifacts** → โหลด `macrorify-clone-debug-apk`
3. แตก zip ที่ได้ → ติดตั้ง `app-debug.apk` (ต้องอนุญาต "ติดตั้งจากแหล่งที่ไม่รู้จัก" ให้เบราว์เซอร์/file manager)

### แก้โค้ดรอบถัดไป
แก้ไฟล์ใน Termux ด้วย `nano` หรือแอป editor อื่น แล้ว:
```bash
git add . && git commit -m "fix" && git push
```
Actions จะ build ให้ใหม่อัตโนมัติทุกครั้ง

## เส้นทาง B: AndroidIDE (build บนเครื่องเลย)
1. โหลด AndroidIDE จาก https://androidide.com หรือ F-Droid
2. เปิดแอป → ติดตั้ง toolchain ตามที่แอปแนะนำ (JDK 17 + SDK, ~1-2 GB)
3. แตก MacrorifyClone.zip → Open project ในแอป
4. รอ Gradle sync (ครั้งแรกช้ามาก อาจ 10-30 นาทีตามเน็ตและสเปคเครื่อง)
5. กด Build → ได้ APK ติดตั้งทันที

**หมายเหตุ:** ถ้า AndroidIDE ฟ้องเวอร์ชัน AGP ไม่รองรับ ให้ลดเลขใน `build.gradle.kts` ระดับบนสุด
จาก `8.5.0` เป็นเวอร์ชันที่แอปรองรับ (เช็คใน docs ของ AndroidIDE)

## เช็คลิสต์ทดสอบหลังติดตั้ง APK
1. เช็คขนาดจอก่อน: ติดตั้งแอปเช็คความละเอียด หรือดูสเปคเครื่อง แล้วปรับพิกัดใน `Macro.kt` (ค่า default คือ 500,800 / 500,1200 เหมาะกับจอ ~1080x2400)
2. เปิดแอป → ทำ 3 ขั้น permission ตามปุ่ม
3. กด ▶ ที่ปุ่มลอย → ต้องเห็นการแตะเกิดขึ้น 2 จุดสลับกัน วน 3 รอบ
4. ทดสอบ ⏸ ระหว่างเล่น → ต้องหยุดค้าง แล้วกด ▶ ต่อได้
5. ทดสอบ ⏹ → ต้องหยุดสนิท
6. ทดสอบเปิดแอปอื่น (เช่นหน้า home) แล้วกด ▶ → gesture ต้องทำงานข้ามแอปได้

ถ้าข้อ 6 ผ่าน = Accessibility pipeline ทำงานสมบูรณ์ พร้อมไป Phase 7
