# MindNest Android — বাংলা নির্দেশিকা

**MindNest** একটি Native Android APK প্রজেক্ট। এটি PWA নয়। Android Studio/Kotlin/Jetpack Compose দিয়ে তৈরি এবং সম্পূর্ণ Offline-first হওয়ার জন্য সাজানো।

## আপনার শর্ত অনুযায়ী

- কোনো Internet permission নেই।
- Google Drive, Cloud Sync, Login/Account নেই।
- AI, Premium, Subscription, Ads বা Billing নেই।
- Map, Topic, Document, Task ও Sheet ফোনের private SQLite database-এ সেভ হয়।
- Android File Picker দিয়ে JSON Backup Export/Import করা যায়।
- Android Auto Backup বন্ধ রাখা হয়েছে।
- অ্যাপ আনইনস্টল বা App Data clear করার আগে Backup Export করে রাখবেন।

## বর্তমান ফিচার

- **Maps:** Mind Map তৈরি, Root/Child/Sibling Topic, Topic নির্বাচন, Edit/Delete, রং-ভিত্তিক hierarchy।
- **Docs:** লোকাল নোট/ডকুমেন্ট তৈরি, সম্পাদনা ও মুছে ফেলা।
- **Tasks:** Task, Details, Priority, Due Date, Complete/Incomplete।
- **Sheets:** CSV-ভিত্তিক ছোট Table তৈরি ও সম্পাদনা।
- **More:** Full Workspace JSON Backup/Restore এবং Dark Mode।

এটি Nice Mind-এর সম্পূর্ণ Feature Parity দাবি করছে না। Drag-and-drop infinite canvas, advanced rich-text, image/PDF attachment, presentation, OPML/FreeMind import-export এবং আরও layout ভবিষ্যতে যোগ করতে হবে।

## মোবাইল থেকে GitHub-এ APK তৈরি

সব ফাইল ফোনে আলাদা আলাদা আপলোড করা কঠিন হলে এক-ZIP পদ্ধতি ব্যবহার করুন। বিস্তারিত `MOBILE_UPLOAD_BN.md`-তে আছে। সংক্ষেপে:

১. নতুন GitHub Repository তৈরি করুন।
২. `MindNest-Android-Native-CI-APK-Project.zip` root-এ আপলোড করে Commit করুন।
৩. GitHub-এ **Add file → Create new file** থেকে `.github/workflows/android-ci.yml` তৈরি করুন। আলাদা দেওয়া `MindNest-Android-CI.yml`-এর সম্পূর্ণ লেখা paste করে Commit করুন।
৪. এই Commit-এই Workflow চালু হবে। ZIP-টি runner-এর মধ্যে extract করে build ও test চালাবে।
৫. পরেরবার নতুন source version দিতে ZIP replace করে Commit করুন; অথবা ZIP extract করে সব source file repository-তে রাখলে পরবর্তী Commit-এ সরাসরি সেই files build হবে।

Run শেষ হলে Repository → **Actions** → সর্বশেষ `MindNest Android CI` → **Artifacts** খুলুন:

- `MindNest-Debug-APK` — ফোনে Install করার Debug APK।
- `MindNest-Instrumentation-Test-APK` — emulator test package; এটি সাধারণ অ্যাপ নয়।
- `MindNest-CI-Report-and-Test-Results` — CI Report, Logs, Lint, Unit Test ও Instrumentation Test ফলাফল।

## Workflow কী কী চালায়

- Unit test
- Android Lint
- Debug APK build
- Instrumentation Test APK build
- Offline permission/dependency guard
- Android Emulator-এ UI ও feature test
- Local database এবং backup/restore test
- APK integrity, package identity, merged network-permission check ও SHA-256 verification
- Emulator-এ installed app-এর permission, Auto Backup ও private local database check
- CI Report (Markdown + JSON), JUnit XML results, lint reports ও task logs

কোনো Test fail হলেও Report ও Logs Artifact আপলোড করার চেষ্টা হবে। Build পর্যায় fail হলে Emulator test skipped হবে এবং রিপোর্টে সেটি লেখা থাকবে।

## Local Build

প্রয়োজন: Android Studio, Android SDK Platform 37.1, JDK 17। প্রথমবার Gradle ও dependency ডাউনলোডে Internet লাগবে।

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew connectedDebugAndroidTest
```

## গুরুত্বপূর্ণ

অ্যাপ অফলাইনে চলে; কিন্তু প্রথমবার GitHub Actions-এ build করার সময় GitHub runner Gradle ও Android dependencies ইন্টারনেট থেকে নামাবে। APK তৈরি হলে সেটি ফোনে Install করে অফলাইনে ব্যবহার করা যাবে।
