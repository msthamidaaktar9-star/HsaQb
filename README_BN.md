# Nice Mind-এর মতো Open Source App — Source Collector

এই ZIP-এ ৯টি প্রকল্পের **source code এখনো অন্তর্ভুক্ত নেই**। এতে GitHub Actions collector, repository তালিকা এবং স্থানীয় কম্পিউটারে চালানোর script আছে। এই পরিবেশ থেকে GitHub-এর source archive নামানো সম্ভব হয়নি, তাই এটিকে source snapshot বলে ভুল বোঝানো হচ্ছে না।

## কোন কোন source সংগ্রহ করবে

| প্রকল্প | ধরন | Repository |
|---|---|---|
| Orbit for Android | Android Mind Map | https://github.com/restless-dreams/orbit-android |
| TriliumNext | Notes / Mind Map / Canvas / Table | https://github.com/TriliumNext/Trilium |
| AFFiNE | Workspace / Docs / Whiteboard | https://github.com/toeverything/AFFiNE |
| Mindolph | Mind Map / Markdown / CSV / AI | https://github.com/mindolph/Mindolph |
| Logseq | Knowledge base / Tasks / Whiteboard | https://github.com/logseq/logseq |
| Logseq Mobile v2 | Android / iOS app | https://github.com/logseq/mobile |
| Drawnix | Mind Map / Flowchart / Canvas | https://github.com/plait-board/drawnix |
| Pocket Trilium | Android Trilium app | https://github.com/Nriver/pocket-trilium |
| TriliumDroid | Android Trilium client | https://github.com/FliegendeWurst/TriliumDroid |

## GitHub Actions থেকে source ZIP তৈরি

1. এই ZIP extract করুন।
2. এর ভেতরের ফাইলগুলো একটি নতুন GitHub repository-তে upload/push করুন; `.github/workflows/collect-sources.yml` ফাইলটি যেন একই path-এ থাকে।
3. GitHub repository-তে **Actions** tab খুলুন।
4. **Collect Open Source App Sources** workflow বেছে **Run workflow** চাপুন।
5. কাজ শেষ হলে workflow run-এর **Artifacts** অংশ থেকে `NiceMind-OpenSource-Apps-Source-Code` ডাউনলোড করুন।

Workflow `workflow_dispatch`-এ চলে; নিজে থেকে প্রতিটি push-এ বিশাল source archive নামাবে না।

## নিজের কম্পিউটারে চালানো

Python 3.10+ এবং Git ইনস্টল থাকা দরকার। এরপর:

```bash
python scripts/collect_sources.py --output output
```

ফলাফল:

```text
output/NiceMind-OpenSource-Apps-Source-Code.zip
output/source-code/
```

## কীভাবে source সংগ্রহ হয়

- GitHub-এর public repository থেকে নির্দিষ্ট branch-এর সর্বশেষ shallow snapshot clone করা হয়।
- `--recurse-submodules` ব্যবহার করে Git submodule আনতে চেষ্টা করে।
- `.git` metadata বাদ যায়; তাই এটি full commit history নয়, source snapshot।
- প্রতিটি repository-র README, LICENSE এবং অন্যান্য tracked file যথাসম্ভব অক্ষত রাখা হয়।
- প্রতিটি project folder-এ `UPSTREAM-METADATA.json` থাকে, যেখানে branch, commit SHA, repository URL ও license hint থাকবে।
- কোনো repository clone ব্যর্থ হলে সংগ্রহ চালু থাকবে; report-এ failure দেখাবে। ZIP-এর মধ্যে partial result থাকলেও সেটিকে complete collection ধরে নেবেন না।

## গুরুত্বপূর্ণ লাইসেন্স নোট

প্রতিটি প্রকল্পের নিজস্ব `LICENSE`/notice বহাল রাখুন। এক লাইসেন্স অন্যটির ওপর প্রযোজ্য ধরে নেবেন না। AFFiNE-এর Community Edition সম্পর্কে README MIT বলে, কিন্তু repository-র ভেতরের `LICENSE`, `LICENSE-MIT`, পৃথক component ও enterprise-related notices নিজে পরীক্ষা করুন। কোনো কোড copy, modify, redistribute বা commercial product-এ ব্যবহার করার আগে প্রতিটি source directory-র license ও dependency notices যাচাই করুন।

## সীমাবদ্ধতা

- এটি source collector; এখানে APK বা built application নেই।
- shallow clone হওয়ায় git history থাকে না।
- Git LFS-এ থাকা বড় binary বা submodule যদি আনতে না পারে, collection report-এ বিষয়টি যাচাই করুন।
- upstream branch সময়ের সঙ্গে বদলাতে পারে; ব্যবহৃত commit SHA output metadata-তে সংরক্ষিত থাকবে।
