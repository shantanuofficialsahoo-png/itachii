# ITACHI for Android (v0.9.0)

**উইন্ডোজের মূল ITACHI Jarvis-style AI Assistant-এর সম্পূর্ণ নেটিভ Android পোর্ট (Kotlin + Jetpack Compose)**

GitHub-এ এই ফোল্ডারের সব ফাইল আপলোড করলেই **GitHub Actions** স্বয়ংক্রিয়ভাবে ইনস্টলযোগ্য `.apk` ফাইল তৈরি করে দেবে!

---

## ✨ মূল বৈশিষ্ট্যসমূহ (Features)

- **Holographic Glass Cockpit UI**:
  - রিয়েল-টাইম অ্যানিমেটেড **Aperture Eye / Mechanical Iris** (Standard **Signal Cyan `#80DBED`** এবং **Deep Focus Gold `#F5B85C`** মোড)
  - মূল `Anek.ttf` ও `Oxanium.ttf` ফন্ট এবং আসল 18টি সিন্থেসাইজড v2 সাউন্ড এফেক্ট (`startup`, `wake`, `listen`, `done`, `warning`, `advanced`, `relax`, ইত্যাদি)
  - লাইভ **System Status** (CPU, RAM, Battery, Temperature, Storage, Network)
  - 3D Isometric **Processor Cores** অ্যাক্টিভিটি গ্রাফ
  - **Today Timeline**, **Voice Assistant**, **Storage Bars**, এবং **Research Node Card**
  - ফোন (Portrait) ও ট্যাবলেট/ল্যান্ডস্কেপ (3-Column Cockpit) রেসপন্সিভ লেআউট
- **মাল্টি-ল্যাঙ্গুয়েজ ভয়েস ও ফাস্ট-পাথ রাউটার (Fast-Path Intent Router)**:
  - **বাংলা (Bengali)**, **English**, **हिन्दी (Hindi)** এবং **Hinglish** সাপোর্ট!
  - ইন্টারনেট ছাড়াই কাজ করে: সময়/তারিখ, আজকের প্ল্যান, টাস্ক যোগ/শেষ, রিমাইন্ডার, টর্চ অন/অফ, ভলিউম, মিডিয়া কন্ট্রোল, অ্যাপ ওপেন, গুগল/ইউটিউব সার্চ, সিস্টেম স্ট্যাটাস, ডিপ ফোকাস টগল
- **এজেন্টিক AI ইঞ্জিন (Multi-Provider)**:
  - Google Gemini (ফ্রি টিয়ার + Gemini Live WebSocket হেল্পার), OpenAI (ChatGPT), Anthropic (Claude), OpenRouter, Groq, এবং Custom URL (Ollama / LM Studio)
  - আপনার নিজের API Key সম্পূর্ণ এনক্রিপ্টেড অবস্থায় **Android Keystore (`EncryptedSharedPreferences`)**-এ সেভ থাকে
- **ITACHI Guardian নিরাপত্তা ব্যবস্থা**:
  - প্রতিটি গুরুত্বপূর্ণ অ্যাকশনের আগে আপনার অনুমতি (Approve / Decline) চায়
  - SHA-256 হ্যাশ-চেইনযুক্ত **Append-Only Action Ledger** (টেম্পার-প্রুফ)
  - **Emergency Stop** ও `Resume`
- **লাইভ রিসার্চ ইঞ্জিন**:
  - Wikipedia, Google News RSS, Hacker News, GitHub এবং Open-Meteo Weather থেকে রিয়েল-টাইম তথ্য এনে AI বিশ্লেষণসহ রিসার্চ কার্ড তৈরি করে
- **অপশনাল Screen Hands (Accessibility Service)**:
  - আপনি চালু করলে ITACHI স্ক্রিনের দৃশ্যমান বাটন/টেক্সট পড়তে, ট্যাপ করতে ও স্ক্রল করতে পারে (Guardian-এর অনুমতির অধীনে)

---

## 🚀 GitHub থেকে APK তৈরি করার নিয়ম (How to build APK on GitHub)

1. GitHub-এ একটি নতুন Repository তৈরি করুন (যেমন: `ITACHI-Android`)।
2. এই জিপ ফাইলের ভেতরের সব ফাইল/ফোল্ডার (`.github/` সহ!) আপনার রিপোজিটরিতে আপলোড (push) করুন।
3. রিপোজিটরির **Actions** ট্যাবে যান।
4. **"Build Android APK"** ওয়ার্কফ্লো অটোমেটিক চলবে (প্রথমবার প্রায় 3–5 মিনিট লাগবে)।
5. বিল্ড সফল হলে নিচে **Artifacts** সেকশন থেকে **`ITACHI-Android-Debug-APK`** ডাউনলোড করুন।
6. আনজিপ করে আপনার Android ফোনে `.apk` ফাইলটি ইনস্টল করুন!

> **টিপস:** আপনি চাইলে **Releases** তৈরি করতে `v0.9.0` ট্যাগ push করলেই GitHub নিজে থেকেই APK সংযুক্ত করে Release বানিয়ে দেবে।

---

## 🔑 AI সেটআপ

1. অ্যাপ খুলে নিচের **Config (Settings)** আইকনে ট্যাপ করুন।
2. **Start** বা **AI** ট্যাবে গিয়ে আপনার [Google AI Studio (Gemini)](https://aistudio.google.com/apikey) ফ্রি API Key পেস্ট করে সেভ করুন।
3. **Voice** ট্যাবে আপনার পছন্দের ভাষা সিলেক্ট করুন (`বাংলা`, `English (India) / Hinglish`, `हिन्दी`, `English (US)`)।

---

## 💻 লোকালভাবে বিল্ড (Android Studio / Terminal)

```bash
# Android Studio দিয়ে এই ফোল্ডারটি Open করুন, অথবা Gradle 8.7 দিয়ে:
gradle assembleDebug
```

আউটপুট APK পাবেন: `app/build/outputs/apk/debug/app-debug.apk`

---

## ⚖️ লাইসেন্স ও নোটিশ

কোড MIT লাইসেন্সের অধীনে (`LICENSE`)। নাম, থার্ড-পার্টি ফন্ট (`Anek`, `Oxanium`), এবং আসল ভিজ্যুয়াল প্যাটার্ন সংক্রান্ত গুরুত্বপূর্ণ তথ্য জানতে [`NOTICE.md`](NOTICE.md) ও [`docs/THIRD_PARTY_LICENSES.md`](docs/THIRD_PARTY_LICENSES.md) দেখুন।
