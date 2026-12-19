# Aplikasi Desa – APK Android

APK ini membungkus **Aplikasi Lengkap Desa (Google Apps Script)** menjadi aplikasi Android: ikon di HP, layar penuh, unduh berkas, cetak, dan **notifikasi melayang**. Cukup unggah folder ini ke GitHub lalu build.

## Cara membuat APK (sekali, ± 10 menit)

1. **Buat akun GitHub** (gratis) lalu klik **New repository**. Beri nama bebas (mis. `apk-desa`), pilih *Private* atau *Public*, klik **Create repository**.
2. Klik **uploading an existing file**, lalu **seret (drag & drop) SEMUA isi folder ini** ke halaman itu, termasuk folder `.github`, `android`, `tools`, `assets`. Klik **Commit changes**.
   - Bila folder `.github` tidak ikut terunggah (folder tersembunyi): klik **Add file > Create new file**, ketik nama `.github/workflows/build-apk.yml`, lalu tempel isi file `build-apk.yml` yang ada di root folder ini, klik **Commit**.
3. Buka tab **Actions**. Bila muncul tombol *"I understand my workflows, enable them"*, klik.
4. Pilih **Build APK** (kiri) > **Run workflow**. Isi:
   - **Link tampilan**: halaman yang dibuka di APK. **Disarankan isi dengan link Web App `/exec` langsung**: APK otomatis menutup spanduk Google "Aplikasi ini dibuat oleh pengguna Google Apps Script" sehingga Google Sites tidak diperlukan. Link Google Sites juga boleh dipakai.
   - **Link API**: link Web App berakhiran `/exec` (`https://script.google.com/macros/s/XXXX/exec`). Dipakai untuk **notifikasi melayang** dan **ikon otomatis dari logo aplikasi**. Kosongkan hanya bila Link tampilan sudah berupa `/exec`.
   - **Nama aplikasi**: kosongkan agar otomatis dari aplikasi desa.
   - Kedua link juga bisa diisi permanen di file `app-config.json` (`url`, `api`).
5. Tunggu ± 5–8 menit sampai ada tanda centang hijau. Unduh APK dari:
   - tab **Releases** (sisi kanan halaman utama repo) → file `Aplikasi-Desa.apk` (link bisa dibagikan ke warga), atau
   - halaman run tadi → bagian **Artifacts** → `Aplikasi-Desa-APK`.
6. Kirim file APK ke HP, ketuk untuk memasang (izinkan *pasang dari sumber tidak dikenal*).

## Ikon & nama mengikuti aplikasi
- Saat build, nama aplikasi dan **logo yang diatur di aplikasi desa** diambil otomatis (butuh `Code.gs` versi **2026-12-13.1** atau lebih baru terpasang dan di-deploy). Logo diubah ukurannya untuk semua jenis ikon Android (termasuk ikon bulat/adaptif).
- Ingin logo lain? Unggah file **`logo.png`** (PNG, persegi, ≥ 512 px) ke folder utama repo; file ini didahulukan.
- Bila logo belum diatur di aplikasi, dipakai ikon bawaan (`assets/ikon-default.png`).
- Ganti logo di aplikasi → jalankan **Build APK** lagi, lalu pasang APK baru (timpa yang lama).

## Notifikasi melayang
- Atur di aplikasi: **Pengaturan > Notifikasi > Notifikasi Melayang di Aplikasi Android (APK)**. Pilih kabar apa yang tampil: Berita, Pengumuman (teks berjalan), Pembangunan, Galeri, Lapak, Informasi Publik. Hanya data publik yang dikirim.
- HP memeriksa kabar baru tiap ± 15 menit, walau aplikasi ditutup. Kabar yang sudah pernah tampil tidak diulang.
- Saat pertama dibuka, izinkan **Notifikasi** (Android 13+). Agar tidak tertunda, di pengaturan HP set baterai aplikasi ini ke *Tanpa batasan*.
- **Notifikasi pribadi** (setelah login di APK; berhenti setelah menekan Keluar):
  - Akun **warga/pemohon**: tahapan pengajuan surat (diterima → diproses → penomoran → verifikasi → selesai), tahapan perubahan data warga (diverifikasi/disetujui/ditolak), dan ulang tahun (diri sendiri & anggota keluarga).
  - Akun **perangkat desa/petugas**: buku tamu baru, permintaan surat baru, ajuan perubahan data warga baru, dan ulang tahun warga — hanya untuk modul yang boleh diakses akunnya (dan dusunnya, untuk akun kepala dusun).
  - Syarat: HP harus login sekali di APK; sesi login boleh habis, notifikasi tetap jalan sampai menekan **Keluar**.
- Mengubah pilihan di pengaturan langsung berlaku tanpa memasang ulang APK (build APK ulang hanya perlu karena ada kode Android baru, mis. update ini).

## Info pembaruan di aplikasi
- Di bagian bawah aplikasi, bila APK di HP lebih lama dari Release terakhir, muncul **"Update APK tersedia"**; mengetuk tulisan *Versi aplikasi* langsung mengunduh APK terbaru dari GitHub. Repository GitHub harus **Public** agar bisa diunduh warga (atur nama repo di Pengaturan > Notifikasi aplikasi).
- Setiap Run workflow membuat Release baru (nomor naik otomatis); HP yang masih memakai nomor lebih kecil akan diberi tahu.

## Catatan
- Semua tautan `/exec` yang dibuka dari dalam APK (mis. halaman verifikasi surat, tautan di tombol) juga tampil tanpa spanduk Google. Tautan `/exec` yang dibuka di browser HP biasa (di luar APK) tetap memunculkan spanduk; itu aturan Google dan tidak bisa dihilangkan dari aplikasi.
- Aplikasi harus di-deploy sebagai Web App dengan akses **Siapa saja** (sama seperti untuk membuka beranda publik).
- Update tampilan/fitur aplikasi desa (Apps Script) **tidak perlu** build ulang APK, cukup deploy versi baru dengan link `/exec` yang sama. Build ulang APK hanya bila link, nama, atau logo berubah.
- APK ditandatangani dengan kunci `android/app/desa.keystore` (sandi `desa12345`) agar APK baru bisa menimpa APK lama. Untuk dibagikan di luar Play Store ini cukup; jangan pakai untuk Play Store.
- Pembatasan: cetak memakai fitur cetak Android (pilih "Simpan sebagai PDF"); berkas unduhan tersimpan di folder **Unduhan**.

## Build otomatis
APK dibuild otomatis dan dipublikasikan di **Releases** (tanda pemicu tertulis di deskripsi rilis) bila:
1. **Ada file yang berubah** di repository (push ke `main`/`master`, selain file `.md`), termasuk `app-config.json`.
2. **Pengaturan aplikasi berubah** (nama atau logo di Pengaturan aplikasi desa). Diperiksa otomatis tiap 6 jam; bila tidak berubah, tidak ada build.
3. Manual: tab Actions > Build APK > Run workflow.

Catatan: GitHub menonaktifkan jadwal otomatis bila repository tidak ada aktivitas 60 hari; aktifkan kembali di tab Actions bila itu terjadi. Repository harus **Public** agar warga bisa mengunduh dari Releases.

## Kamera (selfie absensi, Kinerja, unggah foto)
Setiap kolom unggah foto (`<input type="file">`) di aplikasi/halaman mana pun (termasuk aplikasi Absensi dan Kinerja) kini menampilkan pilihan: **Kamera depan (selfie)**, **Kamera belakang**, atau **Galeri/berkas**. Halaman yang memakai kamera langsung di browser (getUserMedia) juga didukung dan meminta izin kamera sekali. Izin Kamera & Lokasi harus diizinkan di HP (Pengaturan > Aplikasi > SID Mutiara > Izin).

## Launcher awal
Saat aplikasi dibuka tampil launcher logo beranimasi (`SplashView.java`) sampai halaman siap. Logo & nama otomatis mengikuti pengaturan aplikasi (`splash_logo.png` dibuat oleh `tools/prepare.py`).
