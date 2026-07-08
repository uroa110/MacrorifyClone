#!/data/data/com.termux/files/usr/bin/bash
# push_to_github.sh — รันครั้งเดียวใน Termux เพื่อ push โปรเจกต์ขึ้น GitHub
# ก่อนรัน: สร้าง repo เปล่าชื่อ MacrorifyClone บนเว็บ GitHub ไว้ก่อน (ไม่ต้องติ๊ก README)

set -e

echo "=== Macrorify Clone → GitHub ==="
read -p "GitHub username: " GH_USER
read -sp "Personal Access Token (ไม่แสดงตอนพิมพ์): " GH_TOKEN
echo ""
REPO_NAME="${1:-MacrorifyClone}"

if [ ! -f "settings.gradle.kts" ]; then
  echo "❌ ต้อง cd เข้าโฟลเดอร์ MacrorifyClone ก่อนรันสคริปต์นี้"
  exit 1
fi

git init -b main 2>/dev/null || true
git add .
git -c user.name="$GH_USER" -c user.email="$GH_USER@users.noreply.github.com" \
    commit -m "Phase 1-6 scaffold" 2>/dev/null || echo "(ไม่มีอะไรใหม่ให้ commit)"

git remote remove origin 2>/dev/null || true
git remote add origin "https://$GH_USER:$GH_TOKEN@github.com/$GH_USER/$REPO_NAME.git"
git push -u origin main

# ลบ token ออกจาก remote url ทันทีหลัง push เพื่อไม่ให้ค้างใน config
git remote set-url origin "https://github.com/$GH_USER/$REPO_NAME.git"

echo ""
echo "✅ Push สำเร็จ!"
echo "เปิดดู build ได้ที่: https://github.com/$GH_USER/$REPO_NAME/actions"
echo "รอ ~3-5 นาที แล้วโหลด APK จากส่วน Artifacts ของ run ล่าสุด"
