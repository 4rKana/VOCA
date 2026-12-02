# VOCA — Pelatih Presentasi Audio Lokal

Aplikasi Android native berbasis **Kotlin** dan **Jetpack Compose (Material 3)** untuk membantu pengguna berlatih presentasi berbahasa Indonesia melalui perekaman audio lokal, analisis sinyal audio (DSP), transkripsi lokal bersyarat PoC (STT), dan layar review hasil latihan.

> **Target Rilis (`D-010`):** Publikasi aplikasi pada track **Production** Google Play Store adalah target wajib proyek ini.  
> **Dokumentasi Proyek:** Lihat [VOCA-Vault/README.md](VOCA-Vault/README.md) untuk visi produk, arsitektur, backlog `VOCA-01` s.d. `VOCA-20`, Decision Log, dan checklist rilis.

## Tim Pengembang
- Arya Fabio Ismail
- Fahri
- Damar

*(Penetapan jalur kerja dan assignee final dicatat di [VOCA-Vault/03-Execution/01-Pembagian-Tim-dan-Jalur-Kerja.md](VOCA-Vault/03-Execution/01-Pembagian-Tim-dan-Jalur-Kerja.md)).*

## Arsitektur & Lingkup MVP
- **Fondasi Inti:** Proyek presentasi, target durasi, *cue cards*, perekaman `AudioRecord` (PCM 16-bit, 16 kHz, Mono -> `.wav`) dengan microphone Foreground Service, penyimpanan lokal privat (`Room` + `filesDir`), playback (`Media3 ExoPlayer`), serta catatan *timestamp* manual.
- **Dual-Phase Pipeline:**
  - **Fase 1 (Real-Time DSP Kotlin):** kalibrasi *noise floor*, level sinyal relatif (RMS/dBFS), VAD/marker jeda hening (`LONG_PAUSE`), serta kandidat prosodi/segmen voiced (eksperimental, perlu validasi).
  - **Fase 2 (Pasca-Rekam STT Lokal — Bersyarat PoC):** kandidat runtime `sherpa-onnx` + Whisper multilingual INT8 (`id`). Fitur transkrip, WPM, dan kandidat *filler* leksikal hanya dipromosikan ke MVP jika lolos *Kill Switch PoC* (`VOCA-07`).
- **Arsitektur Paket:** `core/audio`, `core/dsp`, `core/stt`, `core/data`, `domain/contract`, `domain/model`, dan `ui/` (Jetpack Compose Material 3 + Navigation Compose).

## Alur Kerja GitHub (`D-017`)
Repositori ini menggunakan **`main` sebagai satu-satunya branch integrasi** (**tidak ada branch `develop`**):
1. **Satu GitHub Issue = satu branch = satu Pull Request.**
2. Buat branch dari `main` terbaru dengan format `issue/<nomor-issue>-<deskripsi-singkat>` (contoh: `issue/4-room-storage`).
3. Buka Pull Request **langsung ke `main`** dengan menyertakan `Closes #<nomor-issue>`.
4. Pastikan review dan seluruh required CI checks (`lintDebug`, `testDebugUnitTest`, `assembleDebug`) lulus.
5. Hanya project owner yang melakukan merge akhir ke `main` menggunakan **Squash and Merge**, lalu hapus branch kerja.

Detail lengkap: [VOCA-Vault/03-Execution/04-Git-Workflow-dan-Standar-Kode.md](VOCA-Vault/03-Execution/04-Git-Workflow-dan-Standar-Kode.md).

## Keamanan Repositori
Jangan pernah meng-commit kredensial rilis (`*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, service account JSON), file model AI besar (`*.onnx`, `*.bin`, `*.tflite`), artefak build (`*.apk`, `*.aab`), atau rekaman audio pribadi (`*.wav`).

## Cara Build & Verifikasi Lokal
1. Clone repositori dan buka di Android Studio.
2. Jalankan pemeriksaan baseline (sesuai CI):
   ```bash
   ./gradlew lintDebug testDebugUnitTest assembleDebug
   ```
3. Untuk build release `.aab`, salin `keystore.properties.example` menjadi `keystore.properties` (jangan di-commit), isi kredensial upload keystore lokal Anda, lalu jalankan:
   ```bash
   ./gradlew bundleRelease
   ```
