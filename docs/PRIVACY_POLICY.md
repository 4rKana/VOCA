# Kebijakan Privasi / Privacy Policy — VOCA

> **Status dokumen:** Draft baseline (`VOCA-14`). Sebelum dipublikasikan ke Play Console / GitHub Pages, seluruh pernyataan mengenai jaringan, unduhan model STT, backup, dan SDK pihak ketiga wajib diaudit ulang terhadap *merged manifest* dan build rilis final.

Terakhir diperbarui / Last updated: 2 Desember 2026

---

## Bahasa Indonesia

VOCA adalah aplikasi latihan presentasi audio untuk Android yang dirancang dengan pendekatan pemrosesan lokal (*on-device / local-first*).

### 1. Identitas Pengembang & Kontak
- **Aplikasi:** VOCA — Pelatih Presentasi Audio Lokal
- **Tim Pengembang:** Tim Pengembang VOCA (Arya Fabio Ismail, Fahri, Damar)
- **Kontak:** Silakan hubungi tim pengembang melalui repositori proyek ini atau alamat email kontak resmi yang dicantumkan pada halaman Google Play Store VOCA.

### 2. Data & Izin yang Diakses
- **Mikrofon (`RECORD_AUDIO`):** Digunakan hanya ketika pengguna secara aktif memulai sesi latihan presentasi untuk merekam suara serta melakukan analisis sinyal audio (dan transkripsi lokal bila diaktifkan) langsung di perangkat.
- **Foreground Service Mikrofon (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`):** Digunakan agar sesi perekaman yang sedang berlangsung tetap stabil saat layar terkunci atau aplikasi diminimalkan, disertai notifikasi status perekaman.
- **Notifikasi (`POST_NOTIFICATIONS`, opsional pada Android 13+):** Digunakan untuk menampilkan notifikasi status perekaman di *notification drawer*. Penolakan izin ini tidak mencegah fungsi perekaman lokal.
- **Akses Jaringan (`INTERNET`, kondisional):** Apabila fitur transkripsi lokal (*Speech-to-Text*) menggunakan pengunduhan paket model satu kali di dalam aplikasi, koneksi internet hanya digunakan untuk mengunduh berkas model tersebut. VOCA tidak mengunggah rekaman suara, transkrip, maupun catatan presentasi pengguna ke server pengembang. *(Pernyataan ini wajib disesuaikan dengan mekanisme distribusi model pada build Production final.)*

### 3. Penyimpanan, Pemrosesan & Pencadangan Data
- Rekaman audio (`.wav`), daftar proyek presentasi, *cue cards*, hasil analisis, transkrip (bila tersedia), dan catatan evaluasi disimpan di penyimpanan internal privat aplikasi pada perangkat pengguna.
- VOCA tidak mewajibkan pembuatan akun dan tidak menjual atau membagikan rekaman suara maupun data latihan pengguna kepada pihak ketiga.
- Secara default, konfigurasi pencadangan (*Auto Backup*) mengecualikan berkas rekaman audio, berkas model, dan database latihan dari pencadangan cloud otomatis agar data latihan tetap berada di perangkat pengguna. *(Sesuaikan bila kebijakan `D-009` diubah.)*

### 4. Retensi & Penghapusan Data
- Seluruh data latihan disimpan di perangkat pengguna selama pengguna memilih untuk menyimpannya.
- Pengguna dapat menghapus sesi rekaman, proyek presentasi, atau seluruh data aplikasi kapan saja melalui fitur hapus di dalam aplikasi maupun melalui menu Pengaturan Android (*Clear Storage* / *Uninstall*).

---

## English

VOCA is an Android audio presentation coaching application designed with a local-first, on-device processing approach.

### 1. Developer Identity & Contact
- **Application:** VOCA — Local Audio Presentation Coach
- **Developer Team:** VOCA Development Team (Arya Fabio Ismail, Fahri, Damar)
- **Contact:** Please contact the development team via this project repository or the official developer contact email listed on the VOCA Google Play Store page.

### 2. Data & Permissions Accessed
- **Microphone (`RECORD_AUDIO`):** Used solely when the user explicitly starts a presentation practice session to record audio and perform on-device audio signal analysis (and local speech-to-text transcription if enabled).
- **Microphone Foreground Service (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`):** Used to keep an active recording session stable while the screen is locked or the app is in the background, accompanied by an active recording status notification.
- **Notifications (`POST_NOTIFICATIONS`, optional on Android 13+):** Used to display the active recording notification in the notification drawer. Declining this permission does not block local recording.
- **Network Access (`INTERNET`, conditional):** If on-device speech-to-text uses a one-time in-app model download, network access is used solely to download the model package. VOCA does not upload user audio recordings, transcripts, or practice notes to developer servers. *(This section must be verified against the final Production build and merged manifest.)*

### 3. Data Storage, Processing & Backup
- Audio recordings (`.wav`), presentation projects, cue cards, analysis metrics, transcripts (when available), and evaluation notes are stored in the app's private internal storage on the user's device.
- VOCA does not require an account and does not sell or share user audio recordings or practice data with third parties.
- By default, Android Auto Backup rules exclude audio recordings, model files, and the local practice database from automatic cloud backup so practice data remains on the device. *(Update if backup policy `D-009` changes.)*

### 4. Data Retention & Deletion
- All practice data remains on the user's device for as long as the user keeps it.
- Users have full control to delete individual sessions, presentation projects, or all app data at any time through the in-app delete controls or Android Settings (*Clear Storage* / *Uninstall*).
