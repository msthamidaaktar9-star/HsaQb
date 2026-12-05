# মোবাইল থেকে ১ মিনিটে চালু — বাংলা Quick Start

1. GitHub-এ Private repository খুলুন।
2. Project ZIP Extract করুন; শুধু বাইরের `nicemind-apk-audit` ফোল্ডার নয়, এর ভেতরের সব ফাইল/ফোল্ডার Repository root-এ Upload করুন। File Manager-এ hidden file দেখানোর option চালু করে `.github/workflows/apk-audit.yml`-ও Upload করুন।
3. প্রথম upload commit হলেই Action নিজে শুরু হবে।
4. নতুন APK পরীক্ষা করতে `input/app.zip` replace করুন বা `input/app.apk` upload করুন; একসঙ্গে একটিই input রাখুন।
5. **Commit changes** দিন। নতুন commit-এর পর workflow auto-run করবে।
6. Repository → Actions → সর্বশেষ run → নিচের Artifacts থেকে রিপোর্ট ZIP নামান।

Manual Run: Actions → `Nice Mind — Deep APK Audit` → Run workflow → `full` (দুই method) বা `static-only` (শুধু code/resource scan) বাছুন → Run workflow। `allow_network` ডিফল্টে বন্ধ; cloud/API runtime check করতে হলে ঝুঁকি বুঝে manually চালু করবেন।

Full run-এর দুটি Artifact:
- `nice-mind-static-deep-analysis-...`
- `nice-mind-dynamic-emulator-analysis-...`
  - `screen_controls.csv` — স্ক্রিনে দেখা বাটন/টেক্সট/Resource ID-এর তালিকা।

Private repository ব্যবহার করুন। Emulator-এ install করার জন্য raw-root ZIP থেকে তৈরি copy-টি debug-sign হয়; সেটি original app signing certificate ধরে রাখে না। এটি কেবল cloud emulator-এ static/dynamic inspection-এর জন্য।


নোট (v2): স্ক্রিপ্ট ফাইল এডিট করলে workflow নিজে চলবে না। এডিটের পর Actions → Run workflow চাপুন। রিপোর্টে এখন app-কোড আগে দেখানো হয়, library কোড বাদ যায়; `CHANGES-v2-BN.md` দেখুন।
