# MindNest — Mind Map ও Idea Workspace

MindNest হলো মোবাইল-ফ্রেন্ডলি, offline-first Mind Map Progressive Web App (PWA)। Android Chrome থেকে ব্যবহার করা যায় এবং Home Screen-এ Install করা যায়। প্রথম সংস্করণে কোনো server, account বা paid API প্রয়োজন নেই।

## চালু করার নিয়ম

### সহজ উপায় — GitHub Pages

1. ZIP Extract করুন।
2. সব ফাইল একটি নতুন GitHub repository-তে upload করুন। Repository-র নাম যেমন `mindnest` রাখতে পারেন।
3. `Settings → Pages`-এ গিয়ে Build and deployment source হিসেবে **GitHub Actions** নির্বাচন করুন।
4. `main` branch-এ push হলে `.github/workflows/pages.yml` স্বয়ংক্রিয়ভাবে syntax check, test এবং deploy করবে। চাইলে Actions থেকে `Deploy MindNest to GitHub Pages` workflow হাতে চালাতে পারবেন।
5. Deploy সফল হলে `Settings → Pages` বা workflow summary-তে আপনার site URL পাবেন।
6. Android Chrome-এ URL খুলে Browser menu → **Add to Home screen** / **Install app** নির্বাচন করুন।

### নিজের কম্পিউটারে চালানো

Python 3 থাকলে project folder-এ:

```bash
python -m http.server 8000
```

তারপর `http://localhost:8000` খুলুন। ES module ও service worker ঠিকভাবে চালানোর জন্য `file://` দিয়ে index.html খোলার বদলে local web server ব্যবহার করুন।

## এই সংস্করণে যা আছে

- Mind Map-এ Root, Child ও Sibling topic যোগ করা
- Topic title, note, color, priority ও task-complete status সম্পাদনা
- Left/right branch layout, collapse/expand
- Outline, Search এবং task list view
- Mouse, trackpad ও touch দিয়ে canvas pan; mouse wheel ও toolbar দিয়ে zoom
- Undo / Redo
- একাধিক map, duplicate, rename ও delete
- Local browser storage-এ auto-save
- JSON, Markdown, OPML, SVG ও PNG export
- MindNest JSON, Markdown ও OPML import
- Light / Dark theme এবং বাংলা / English UI
- PWA manifest ও offline app-shell cache
- GitHub Actions-এ test ও GitHub Pages deployment

## ডেটা কোথায় থাকে?

MindNest ডেটা বর্তমান browser profile-এর IndexedDB-তে রাখে (বড় ম্যাপ সমর্থিত; পুরনো `localStorage` ডেটা নিজে থেকেই স্থানান্তরিত হয়)। এটি স্বয়ংক্রিয়ভাবে অন্য ফোনে sync করে না। ফোন পরিবর্তনের আগে **Export → MindNest JSON** দিয়ে backup নিন, তারপর অন্য ডিভাইসে JSON import করুন। Browser data clear করলে local maps মুছে যেতে পারে।

## এখনো যা নেই

- Native Android APK / Play Store package
- Multi-device cloud sync বা user account
- Real-time collaboration
- AI generation
- Rich-text blocks, images, attachments বা spreadsheet editor
- Full Freeform canvas / arbitrary node drag positioning
- XMind / FreeMind proprietary import compatibility

এগুলো পরবর্তী সংস্করণের roadmap-এ রাখা হয়েছে; প্রথম সংস্করণে কার্যকর core mind-map editing-কে অগ্রাধিকার দেওয়া হয়েছে।

## লাইসেন্স ও upstream research

এই repository-র নিজস্ব code MIT License-এর অধীনে। আগের source-collector ZIP-এ upstream source ছিল না; সুতরাং MindNest-এর implementation upstream source থেকে কপি করা নয়। পণ্যের ধারণা ও feature planning-এর জন্য Orbit, TriliumNext, AFFiNE, Mindolph, Logseq, Drawnix এবং Trilium Android client-গুলোর প্রকাশিত README / documentation পর্যালোচনা করা হয়েছে। বিস্তারিত: [`UPSTREAM-SOURCE-REVIEW.md`](UPSTREAM-SOURCE-REVIEW.md)।
