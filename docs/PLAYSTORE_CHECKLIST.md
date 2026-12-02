# Checklist Kesiapan Launch Google Play Store

- [ ] `compileSdk = 36` dan `targetSdk = 36`
- [ ] Edge-to-Edge UI aktif dan aman terhadap *window insets*
- [ ] Predictive Back Navigation berfungsi normal
- [ ] Runtime permission `RECORD_AUDIO` disertai penjelasan (*rationale*)
- [ ] `FOREGROUND_SERVICE_MICROPHONE` terkonfigurasi dengan notifikasi aktif
- [ ] Adaptive Icon (foreground, background, monochrome) + Splash Screen API
- [ ] Build release `.aab` aktifkan R8 (`isMinifyEnabled = true`, `isShrinkResources = true`)
- [ ] Kompatibel 16 KB page size
- [ ] Privacy Policy aktif via URL publik (GitHub Pages) & form Data Safety terisi
- [ ] Aset Store Listing lengkap (App Icon 512x512, Feature Graphic 1024x500, >= 4 screenshot)
