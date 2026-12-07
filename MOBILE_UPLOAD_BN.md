# ফোন থেকে GitHub-এ MindNest CI চালু করার নির্দেশনা

এই প্রজেক্টের v1.1.0-তে Nice Mind-এর মতো visual two-sided Mind Map canvas, Root/Child/Sibling topic, Topic note/color এবং Map/Outline view যোগ হয়েছে। `push` হলেই GitHub Actions workflow স্বয়ংক্রিয়ভাবে রান হয়। ফোন থেকে সবচেয়ে কম ফাইল আপলোডের পদ্ধতি:

1. GitHub-এ একটি খালি repository তৈরি করুন।
2. Project ZIP-টি repository-র root-এ ঠিক এই নামে upload করুন: `MindNest-Android-Native-CI-APK-Project.zip`। Commit করুন। এই পর্যায়ে workflow ফাইল না থাকায় Actions run হবে না।
3. এরপর **Add file → Create new file** খুলুন। File name দিন `.github/workflows/android-ci.yml`। ডাউনলোড করা `MindNest-Android-CI.yml`-এর পুরো লেখা সেখানে paste করে commit করুন। এই commit-এ GitHub Actions চালু হবে এবং ZIP-টি runner-এ extract করে build/test করবে।
4. ZIP-only পদ্ধতিতে পরবর্তী সময়ে নতুন source version দিতে ZIP file replace করে commit করুন; workflow আবার extract করে build করবে। চাইলে কোনো সময় ZIP extract করে সব project file/folder repository root-এ upload করতে পারেন। তখন repository-র source files সরাসরি build হবে; ZIP extraction skip হবে।

## Run শেষে যে Artifact পাবেন

- `MindNest-Debug-APK` — install করার Debug APK
- `MindNest-Instrumentation-Test-APK` — emulator test package
- `MindNest-CI-Report-and-Test-Results` — Markdown/JSON CI report, task logs, lint report এবং JUnit XML/HTML

GitHub app বা browser-এ **Repository → Actions → MindNest Android CI → সর্বশেষ run → Artifacts** থেকে ফাইলগুলো পাবেন। CI report/logs failure হলেও upload হবে। Debug APK কেবল build সফল হলে পাওয়া যাবে।
