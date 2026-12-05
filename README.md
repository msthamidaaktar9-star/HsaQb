# Nice Mind APK — Static + Dynamic Deep Audit (GitHub Actions)

এই repository ফোনের GitHub app বা মোবাইল browser থেকেই চালানো যায়। `input/`-এ APK/ZIP Upload করে Commit করলে **GitHub Actions নিজে থেকেই পূর্ণ Analysis শুরু করবে**। চাইলে Actions → Run workflow থেকেও `full` অথবা `static-only` বেছে নেওয়া যাবে।

এটি original Android Gradle project তৈরি করে না এবং APK-কে source project হিসেবে rebuild করে না। এটি APK-এর DEX/resources decode করে এবং আলাদা, disposable GitHub-hosted Android Emulator-এ নিরাপদ সীমার মধ্যে UI navigation পর্যবেক্ষণ করে।

> **v2:** ত্রুটি-সংশোধিত সংস্করণ। বিস্তারিত পরিবর্তন `CHANGES-v2-BN.md`-এ। স্ক্রিপ্ট (`analyzer/`, `dynamic/`, `scripts/`) বদলালে আর স্বয়ংক্রিয় run হয় না; শুধু `input/` বদলালে হয়। স্ক্রিপ্ট বদলে পরীক্ষা করতে Actions → Run workflow ব্যবহার করুন।

## দুইটি Analysis Method

### Method 1 — Static Reverse Engineering + Deep Code Analysis

- APK/ZIP inventory, SHA-256, file type, DEX, native library ও embedded asset inventory.
- Binary AndroidManifest decode: package/version, SDK, Activity, Service, Receiver, Provider, permissions, intent-filter.
- `resources.arsc`, XML, layout, string, resource ID, button-like view, clickable ID এবং XML `onClick` evidence.
- JADX decompilation ও Apktool resource/Smali decode.
- `R.id` UI reference ↔ layout ID crosswalk.
- Android View listener, Kotlin lambda, Compose `clickable`/`combinedClickable` এবং long-click evidence.
- Navigation/Intent/Fragment/ViewPager clue.
- AI/LLM, Billing, Firebase, WebView, OCR, image, cloud SDK clue.
- SharedPreferences, Room, SQLite, DataStore, file access, WorkManager ও alarm/background work clue.
- URL/domain/path inventory; query values report-এ বাদ দেওয়া হয়.
- Name-match ভিত্তিক heuristic method-call edges, CSV-তে caller/callee নাম ও source line.
- Security review candidate যেমন WebView JavaScript bridge, cleartext opt-in, TLS customization. এগুলো vulnerability verdict নয়.

### Method 2 — Dynamic Android Emulator Exploration

- GitHub-hosted Android Emulator boot করে APK install/launch.
- আপনার raw APK-root ZIP হলে temporary APK বানিয়ে disposable debug key দিয়ে sign করে—শুধু emulator install-এর জন্য.
- UIAutomator hierarchy XML এবং screenshot সংরক্ষণ.
- Home, Mind Map, Doc, Todo, Sheet, Mine/Settings, Search, Folder, Outline, Template, Menu ইত্যাদি strict allowlist navigation label খোঁজে.
- সীমিত সংখ্যক screen transition অনুসরণ করে event log/flow report তৈরি.
- App logcat, install log ও runtime package information সংগ্রহ.

**Dynamic safety:** Explorer নিজে থেকে Delete/Remove, Purchase/Subscribe, Login/Logout, Export/Share, Backup/Restore, Upload/Sync বা Permission Grant চাপবে না। এটি fuzz testing, penetration testing বা সম্পূর্ণ functional QA নয়। Screen-এর কোনো feature যদি login, server, payment, external account বা permission-এর ওপর নির্ভর করে, তা অজানা/untested থাকতে পারে।

## ফোন থেকে শুরু করার নিয়ম

### A. প্রথমবার Repository তৈরি

1. GitHub app বা `github.com` খুলুন।
2. একটি **Private repository** তৈরি করুন, যেমন `nice-mind-apk-audit`।
3. এই ZIP project Extract করে সব ফাইল Repository-তে Upload করুন। `.github/workflows/apk-audit.yml` ফাইলটি অবশ্যই রাখতে হবে।
4. `input/app.zip`-এ থাকা নমুনাটি আপনার দেওয়া Nice Mind 11.6.0 ZIP। চাইলে এটি রেখে প্রথম Run করতে পারেন।
5. Upload commit হলেই `push` trigger-এর কারণে workflow নিজে শুরু হবে।

### B. পরবর্তীতে ফোন থেকে নতুন APK/ZIP পরীক্ষা

1. Repository → `input/` folder খুলুন।
2. পুরনো `app.zip` delete/replace করুন অথবা নতুন ফাইল `app.apk` নামে Upload করুন। একসঙ্গে একাধিক APK/ZIP রাখবেন না—workflow `app.apk`-কে অগ্রাধিকার দেয়, অন্যথায় নাম অনুযায়ী প্রথম file নেয়।
3. **Commit changes** চাপুন।
4. Commit-এর সঙ্গে সঙ্গে Actions workflow স্বয়ংক্রিয়ভাবে শুরু হবে।

GitHub web uploader-এ একক ফাইলের size limit এলে বড় APK-কে split করে ZIP-এর ভেতরে রাখার চেয়ে Git LFS বা Release asset workflow ব্যবহার করতে হবে; বর্তমান starter-এ সাধারণ Git file upload প্রত্যাশা করা হয়েছে।

### C. Actions থেকে Manual Run

1. Repository → **Actions** → **Nice Mind — Deep APK Audit** খুলুন।
2. **Run workflow** চাপুন।
3. `analysis_mode` বাছুন:
   - `full`: Static + Deep + Android Emulator Dynamic Analysis.
   - `static-only`: DEX/resource/code analysis; Emulator job বাদ.
4. `exploration_steps` 1–60 এর মধ্যে দিন (default 28)।
5. `allow_network` default বন্ধ রাখুন; কেবল network-dependent feature নিজে পরীক্ষা করতে চাইলে সচেতনভাবে চালু করুন।
6. **Run workflow** চাপুন।

## রিপোর্ট কোথায় পাবেন?

একটি সফল Full run-এ সাধারণত দুটি Artifact তৈরি হবে:

### 1. `nice-mind-static-deep-analysis-...`

- `REPORT.md` — Manifest, APK structure, resources, UI ও feature candidate summary.
- `DEEP_ANALYSIS.md` — listener, navigation, SDK, storage, integration, call graph clues.
- `report.json`, `deep_findings.json` — structured results.
- `inventory.csv`, `class_index.csv`.
- `callsite_evidence.csv`, `navigation_clues.csv`, `method_call_edges.csv`.
- `smali_click_events.csv`, `smali_navigation_clues.csv`, `smali_invoke_edges.csv` — সরাসরি DEX/Smali invoke ও listener clue.
- `apktool/` — decoded resources, Manifest ও Smali.
- `jadx/` — Java-like decompiled source.
- `extracted_strings.txt`, `logs/`.

### 2. `nice-mind-dynamic-emulator-analysis-...`

- `DYNAMIC_REPORT.md` — Runtime navigation summary.
- `dynamic-summary.json`, `events.jsonl`, `events.csv`, `screen_controls.csv` — প্রতিটি Captured screen-এর visible text/control/resource ID.
- `screenshots/*.png` — screen capture.
- `ui_hierarchy/*.xml` — UIAutomator tree.
- `logcat.txt`, `install.log`, `launch.log`, `package-info*.txt`.

Workflow run page-এর Summary-তেও report-এর মূল অংশ লেখা থাকবে। Artifact retention বর্তমানে 14 দিন।

## Deep Analysis কীভাবে পড়বেন?

1. প্রথমে `REPORT.md`-এ package, activities, permissions, UI layout, clickable ID এবং feature candidate পড়ুন।
2. তারপর `DEEP_ANALYSIS.md` খুলে navigation ও listener evidence দেখুন।
3. `callsite_evidence.csv`-এ click/listener pattern-এর source file ও line দেখুন।
4. `navigation_clues.csv` থেকে screen transition/Intent/Fragment route-এর সূত্র অনুসরণ করুন।
5. `method_call_edges.csv`-এ handler/method নামের সম্ভাব্য call relation দেখুন। এটি exact bytecode call graph নয়; overloaded/obfuscated code-এ ভুল বা অসম্পূর্ণ হতে পারে।
6. Dynamic artifact-এর screenshot ও XML দেখে বাস্তব screen flow যাচাই করুন।
7. একই `resource-id` static UI crosswalk এবং dynamic UI XML-এ মিলিয়ে দেখুন।

## গুরুত্বপূর্ণ Signing ও Runtime সীমাবদ্ধতা

আপনার আপলোড করা `Nice Mind [11.6.0].zip` হলো APK-এর root entries-সহ ZIP; এটি signed APK নয়। Dynamic method পরীক্ষার জন্য pipeline temporary APK বানিয়ে disposable debug certificate দিয়ে sign করে। এর অর্থ:

- Original APK signature/certificate থাকে না.
- Original signer-নির্ভর login, licensing, integrity check, Google services বা server API কাজ নাও করতে পারে.
- এটি আপনার ফোনে install করার জন্য release APK নয়; কেবল temporary emulator test copy.
- Split APK bundle হলে base ও প্রয়োজনীয় splits একসঙ্গে install করতে হয়; starter এখনও single-APK workflow ধরে.
- এই আপলোড করা build-এ native `.so` পাওয়া গেছে `arm64-v8a` ও `armeabi-v7a`-তে; `x86_64` native library নেই। Workflow Google Play x86_64 emulator image ব্যবহার করে, যেখানে ARM NDK translation সমর্থন থাকতে পারে, কিন্তু নিশ্চয়তা নেই। Install/runtime সমস্যা হলে dynamic artifact-এর `install.log` ও ABI তথ্য দেখুন।

## নিরাপত্তা ও Privacy

- Repository **Private** রাখুন। APK, source decompile, endpoint, log ও screenshot-এ গোপন/কপিরাইটযুক্ত তথ্য থাকতে পারে।
- অজানা APK কখনো ব্যক্তিগত ফোনে চালাবেন না। Dynamic analysis disposable cloud emulator-এ চলে।
- Workflow-এর `permissions` শুধু `contents: read`; repository-তে write/publish করে না।
- Emulator network default-এ বন্ধ থাকে; এতে telemetry/exfiltration ঝুঁকি কমে, তবে cloud/AI/network feature runtime-এ কাজ নাও করতে পারে। Manual Run-এ `allow_network` চালু করলে Emulator-এর Internet access সক্রিয় হবে।
- Runtime logs-এ token/secret-এর সাধারণ pattern redacted হয়, কিন্তু সব secret শনাক্ত করা সম্ভব নয়। Public share করার আগে artifact হাতে দেখে নিন।
- Network endpoint শনাক্ত করা মানেই server-এ request পাঠানো বা TLS traffic decrypt করা নয়। এই pipeline MITM, certificate pinning bypass, account bypass বা paywall bypass করে না।

## Tools

- JADX: DEX → Java-like source.
- Apktool: Manifest/resources/Smali decode.
- Android Emulator Runner + ADB/UIAutomator: isolated runtime navigation.
- Python standard library: inventories, event evidence, report assembly.
- `tests/selftest.py`: static job-এর শুরুতে synthetic fixture দিয়ে স্ক্রিপ্টগুলোর self-test চলে।
- `scripts/run-dynamic.sh`: Emulator step এই bash script চালায় (inline `script:`-এর প্রতি লাইন আলাদা `sh` shell-এ চলে বলে)।

## Reproducibility

`install-tools.sh` ডিফল্টে latest release নেয় (GitHub token সহ, তাই rate-limit কম)। সম্পূর্ণ reproducible audit চাইলে workflow-র install step-এ `JADX_VERSION=v1.5.3`-এর মতো `env` যোগ করে version pin করুন (`APKTOOL_VERSION`-ও একই)। GitHub-hosted runner-এ emulator run এবং workflow-এর duration/quota repository plan/runner availability-এর ওপর নির্ভর করে।
