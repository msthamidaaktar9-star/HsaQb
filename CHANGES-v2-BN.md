# v2 পরিবর্তনের তালিকা

## ঠিক করা বড় ত্রুটি
1. **Emulator step:** inline `script:` বাদ; `scripts/run-dynamic.sh` (bash) চালানো হয়। আগে প্রতি লাইন আলাদা `sh -c` (dash)-এ চলত বলে `set -o pipefail`, `[[ ]]`, array ভেঙে যেত।
2. **ভুল জায়গা থেকে কাটা:** সব CSV/JSON এখন app → unknown → library ক্রমে সাজানো; library কোড বাদ। R8 সব package-নাম বদলে দিলেও কাজ করে (manifest-এর package ও component থেকে app prefix বের করা হয়; অচেনা package "other" হিসেবে রাখা হয়)। প্রতিটি সারিতে `bucket` কলাম আছে।

## মান বাড়ানো
- **Feature detection:** পুরো শব্দ ও camelCase মেলানো (`ai` আর `main`-এ মেলে না), শুধু app/other কোড ও UI text থেকে, `.dex` string বাদ; ফলাফলে hit-সংখ্যা ও strong/weak।
- **SDK pattern:** `llm`, `prompt`, `OCR`-এর মতো ঢিলে pattern সংকীর্ণ করা হয়েছে।
- **Obfuscation:** class-নামের ৫০%-এর বেশি ১–২ অক্ষর হলে অর্থহীন source-level name-match call edge বাদ; smali invoke edge ব্যবহার করুন।
- **`else if` ভুলভাবে method ধরা** বন্ধ।
- **Dynamic explorer:** Compose-এর label-সহ non-clickable child-এর clickable parent ট্যাপ; first-run dialog (Skip/Agree/OK…) dismiss; permission dialog সবসময় Deny (Grant কখনো নয়); `uiautomator dump` ৩ বার retry; অ্যাপ থেকে বেরিয়ে গেলে relaunch; ৩ ধাপ পর্যন্ত Back; স্ক্রিনশট নম্বর আর ওভাররাইট হয় না; নিজের label যোগ করতে `dynamic/labels.txt`।
- **`install-tools.sh`:** `python3`; GitHub token (rate-limit এড়াতে); `JADX_VERSION` / `APKTOOL_VERSION` দিয়ে pin।
- **Workflow:** push trigger শুধু `input/**`; summary ৯০০ KB-এ ছাঁটা (GitHub-এর ১ MiB সীমা); static job-এর শুরুতে `tests/selftest.py`।

## সীমাবদ্ধতা (এখনও)
- বাস্তব JADX/Apktool/Emulator এখানে চালানো যায়নি; শুধু synthetic fixture ও আপনার `app.zip`-এ run.py-এর inventory অংশ পরীক্ষা হয়েছে। প্রথম আসল run-এর log দেখে দরকারে আবার ঠিক করতে হতে পারে।
- Dynamic exploration এখনও login/subscription-নির্ভর screen ও Canvas-আঁকা control পাবে না।
