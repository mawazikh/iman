#!/bin/sh
# تحديث فيد خطب ودروس من قنوات يوتيوب ورفعه على main.
# سطر واحد:  sh /tmp/repo-push/scripts/refresh.sh
set -e
cd "$(dirname "$0")/.."
git pull -q --rebase --autostash origin main || true
python3 scripts/update_feeds.py
git add feeds/lectures.json
if git diff --cached --quiet; then
  echo "مفيش جديد — الفيد زي ما هو"
else
  git -c user.name="Iman Builder" -c user.email="builder@local" \
      commit -q -m "تحديث تلقائي: فيد خطب ودروس"
  git push -q origin main
  echo "اتحدّث واترفع"
fi
