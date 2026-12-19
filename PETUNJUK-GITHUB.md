# Panduan GitHub: APK yang bisa menimpa aplikasi lama

Tujuannya: setiap kali Anda mengunggah perubahan, GitHub membangun APK baru, menerbitkannya sebagai **Rilis**,
dan aplikasi di HP menampilkan spanduk "Versi baru tersedia" yang langsung mengarah ke APK terbaru.
APK baru **menimpa** aplikasi lama (tidak perlu dihapus), asalkan ditandatangani dengan kunci yang sama.

## A. Kunci tanda tangan (SEKALI SAJA)

Android hanya mau menimpa aplikasi bila APK baru memakai kunci yang sama. Kunci sudah dibuatkan:
`takmir-release.jks` dengan dua berkas pendamping: `KEYSTORE_BASE64.txt` dan `KEYSTORE_PASSWORD.txt`.

1. Buka repositori di GitHub, klik **Settings**, lalu **Secrets and variables** > **Actions**.
2. Klik **New repository secret**.
   - Name: `KEYSTORE_BASE64`. Secret: buka `KEYSTORE_BASE64.txt` dengan Notepad, tekan Ctrl+A lalu Ctrl+C, lalu tempel. Klik **Add secret**.
3. Klik **New repository secret** lagi.
   - Name: `KEYSTORE_PASSWORD`. Secret: isi `KEYSTORE_PASSWORD.txt`. Klik **Add secret**.
4. **Simpan `takmir-release.jks` dan `KEYSTORE_PASSWORD.txt` di tempat aman** (Google Drive pribadi atau flashdisk).
   Jangan unggah keduanya ke repositori dan jangan dibagikan. Jika kunci hilang, pembaruan berikutnya tidak bisa
   menimpa aplikasi lama dan semua HP harus menghapus aplikasi lebih dulu.

## B. Repositori harus Publik (agar tautan unduhan bisa dibuka HP)

Rilis di repositori Privat hanya bisa diunduh oleh yang login GitHub, dan aplikasi tidak bisa memeriksa versi barunya.
1. **Settings** > bagian bawah **Danger Zone** > **Change repository visibility** > **Change to public**.
2. Yang terlihat publik adalah kode aplikasi. Kunci dan kata sandinya tetap rahasia karena disimpan di Secrets.

## C. Membangun dan merilis

1. Unggah isi proyek terbaru (folder `app`, `.github`, `gradle.properties`, dan berkas lain) lewat **Add file > Upload files**, lalu **Commit changes**.
   Jika folder `.github` sulit diunggah, buka `.github/workflows/build-apk.yml` di GitHub, klik ikon pensil, hapus isinya, lalu tempel isi `build-apk.yml` dari berkas terpisah yang dikirim.
2. Buka tab **Actions** dan tunggu **Bangun APK** bertanda centang hijau (3 sampai 8 menit).
3. Di halaman utama repositori, kolom kanan, klik **Releases**. Rilis terbaru berisi `Masjid-Al-Uswah.apk`.
4. Tautan APK terbaru yang tetap (bisa dibagikan ke pengurus):
   `https://github.com/NAMA-AKUN/NAMA-REPO/releases/latest/download/Masjid-Al-Uswah.apk`
   (ganti NAMA-AKUN/NAMA-REPO sesuai alamat repositori Anda).

## D. Memasang dan memperbarui di HP

- **Pertama kali dari kunci baru ini:** hapus dulu aplikasi lama yang dipasang dari versi sebelumnya (kuncinya berbeda), lalu pasang APK dari Rilis. Ini yang terakhir kali.
- **Seterusnya:** buka aplikasi. Jika ada rilis lebih baru, di bagian bawah muncul spanduk kuning "Versi baru ... tersedia".
  Ketuk spanduk (atau ketuk tulisan versi di kaki beranda), unduh APK, ketuk berkas yang terunduh, pilih **Perbarui**.
  Data dan pengaturan tetap ada.
- Jika diminta, izinkan "Pasang aplikasi dari sumber ini" untuk peramban yang dipakai mengunduh.

## E. Hal yang perlu diketahui

- Nomor versi naik otomatis (1.6.1, 1.6.2, dst.). Untuk mengganti angka dasarnya, ubah `versiDasar` di `gradle.properties`.
- Setiap unggahan ke cabang utama memicu pembangunan dan membuat rilis baru. Unggah seperlunya.
- Spanduk "Versi baru" hanya bekerja untuk APK yang dibangun lewat GitHub. APK yang dibangun di Android Studio tidak tahu nama repositorinya.

## Mengambil APK (bukan zip)
APK tidak lagi diunggah sebagai Artifacts (GitHub selalu membungkus Artifacts menjadi zip). APK hanya terbit di **Releases** sebagai berkas `.apk` biasa yang langsung bisa dipasang:
`https://github.com/NAMA-AKUN/NAMA-REPO/releases/latest/download/Masjid-Al-Uswah.apk`
Selama kunci tanda tangan (Secrets) tidak berubah, APK baru langsung menimpa aplikasi lama tanpa menghapusnya.
