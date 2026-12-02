# VOCA

Aplikasi Android latihan presentasi audio lokal yang dirancang memenuhi standar rilis Google Play Store.

## Tim Pengembang
- Arya Fabio Ismail
- Fahri
- Dama

## Fitur Utama
- Manajemen proyek presentasi dan *cue cards* (naskah/poin).
- Perekaman audio lokal (100% offline) dengan *Foreground Service* dan timer target durasi.
- Pemutar audio (*playback*), kontrol kecepatan, dan catatan evaluasi berbasis *timestamp*.
- Riwayat sesi latihan, pencarian, dan filter materi.

## Alur Kerja Git (Workflow)
1. `main`: Kode stabil siap rilis `.aab` (dilarang direct push).
2. `develop`: Branch integrasi utama.
3. Buat branch fitur dari `develop`: `feat/nama-fitur` atau `fix/nama-bug`.
4. Buka Pull Request ke `develop` dengan menyertakan `Closes #<nomor-issue>`.

## Cara Build Lokal
1. Clone repositori dan buka di Android Studio.
2. Untuk build release, salin `keystore.properties.example` menjadi `keystore.properties` dan isi kredensial lokal Anda.
3. Jalankan `./gradlew assembleDebug` atau `./gradlew bundleRelease`.
