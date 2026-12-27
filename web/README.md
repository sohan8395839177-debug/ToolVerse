# ToolVerse Web (Companion Website & PWA)

This folder contains the standalone, zero-build, responsive **ToolVerse** website sharing the exact same **250 registered tools & 16 categories** and **3D indigo-blue SaaS design system** as the Android app.

## Run Locally
```bash
cd web
python3 -m http.server 8080
```
Open `http://localhost:8080` in any browser (Chrome/Edge also support **Install App** via PWA).

## Deploy Live (pick any)
- **Firebase Hosting:** Add `"hosting": { "public": "web" }` to `firebase.json`, then run `firebase deploy --only hosting`.
- **Netlify / Vercel:** Set publish directory to `web` (no build command required).
- **GitHub Pages:** Serve the `web/` folder directly.

## What Runs Locally in the Browser vs. Android App
- **Live on Web:** All 250 tools indexed; interactive calculators (Scientific, US 2025 Tax, Mortgage, Loan, BMI/TDEE, Units, Dates, Business), Dev/Text/Crypto utilities (JSON, Base64, URL, JWT, SHA-256/512, UUID, CSPRNG Password), live no-key APIs (Frankfurter FX, Cloudflare DNS, `ipwho.is`, RDAP WHOIS, Ahrefs Crawler IPs, PageSpeed Insights), Canvas Image Studio (Resize, Compress, Filter, Palette, Background Remover, 2×/4× Upscaler, Screenshot Beautifier, SVG→PNG), Signature Pad, QR Generator, `.ics` Calendar Export, and Productivity Hub (`localStorage`).
- **Android-Exclusive Native Features:** On-device Apache PDFBox AES-256 PDF encrypt/decrypt, native MediaMuxer/MediaCodec video & audio DSP processing, and Firebase AI Logic streaming Gemini models (App Check protected, no API keys bundled in the website).
