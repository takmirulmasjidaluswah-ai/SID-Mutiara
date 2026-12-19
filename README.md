# Adzan Takmir (Android)

Aplikasi ini membuka web aplikasi takmir Anda (WebView) dan memutar audio adzan
saat masuk waktu shalat, walau layar mati atau aplikasi ditutup.
Jadwal dan audio diambil dari server Apps Script (halaman `?page=adzanapi`).

## Sebelum membangun APK
1. Pasang pembaruan server v1.78.0: tambahkan `AdzanApi.gs`, timpa `Code.gs`,
   `Kelengkapan.gs`, `Versi.gs`, lalu deploy versi baru.
2. Pastikan di menu Pengaturan TV sudah ada berkas audio adzan di folder audio.
   Berkas yang namanya memuat "adzan" atau "azan" dipakai. Yang memuat "subuh"
   dipakai khusus Subuh. Contoh: `Adzan Makkah.mp3`, `Adzan Subuh Madinah.mp3`.
3. Tes alamat ini di browser: `<URL /exec Anda>?page=adzanapi`
   Harus tampil data jadwal dan daftar audio (JSON).

## Membangun APK (paling mudah)
Pilih salah satu:

**A. Tombol Run "Bangun APK" (Android Studio)**
1. Buka folder proyek ini (File > Open), tunggu Gradle sync selesai.
2. Di bilah atas, daftar di sebelah tombol Run (segitiga hijau) berisi **Bangun APK**.
   Pilih itu, lalu tekan tombol Run. Tidak perlu HP tersambung.
3. Bila daftar kosong: Run > Edit Configurations > + > Gradle, isi Run dengan
   `assembleDebug`, lalu OK dan Run.
4. Hasil: `app/build/outputs/apk/debug/app-debug.apk`
   (klik kanan berkas > Show in Explorer / Reveal in Finder).

**B. Terminal (Android Studio: View > Tool Windows > Terminal)**
- Windows: `gradlew.bat assembleDebug`
- Mac/Linux: `./gradlew assembleDebug`
Bila galat tentang SDK, buat berkas `local.properties` berisi
`sdk.dir=C\:\\Users\\NAMA\\AppData\\Local\\Android\\Sdk` (sesuaikan lokasi SDK Anda; Android Studio biasanya membuatnya sendiri).

**C. Tanpa Android Studio (GitHub)**
Unggah isi folder ini ke repositori GitHub baru. Buka tab Actions > "Bangun APK" > Run workflow.
Setelah selesai, unduh `adzan-takmir-apk` dari bagian Artifacts.

Catatan: menu Build > Generate APKs kadang abu-abu di Android Studio versi baru; cara A atau B tidak bergantung pada menu itu.

## Pemakaian pertama di HP
1. Alamat web app sudah tertanam di aplikasi (`app/src/main/res/values/strings.xml`, nama `url_default`).
   Bila alamat berubah, ubah di berkas itu lalu bangun ulang APK. Alamat tidak bisa diganti dari dalam aplikasi.
2. Ketuk tombol "Adzan" di bar atas:
   - "Segarkan jadwal & audio" mengunduh audio (butuh internet sekali).
   - "Uji adzan sekarang" memeriksa suara.
   - "Izinkan berjalan di latar belakang" disarankan (HP Xiaomi, Oppo, Vivo, Samsung
     sering mematikan aplikasi latar; aktifkan juga "Mulai otomatis" di pengaturan HP).
3. Izinkan notifikasi saat diminta.

## Cara kerja singkat
- Jadwal diambil tiap hari pukul 00:10 dan saat aplikasi dibuka atau HP menyala.
  Bila gagal, dicoba lagi 30 menit kemudian. Alarm tetap berjalan dari jadwal terakhir.
- Alarm memakai `setAlarmClock` (tepat waktu, tahan mode hemat daya).
  Karena itu ikon jam alarm tampil di bilah status HP.
- Suara diputar lewat volume media, jadi mengikuti mode senyap media.
- Tanpa dependensi tambahan: hanya API bawaan Android (minSdk 24 = Android 7).

## Keterbatasan
- Proyek ini belum pernah dikompilasi atau dijalankan di perangkat nyata oleh penyusunnya.
  Bila Android Studio menampilkan galat, kirim teksnya agar diperbaiki.
- APK yang dihasilkan bertanda tangan debug (cukup untuk dipasang langsung, bukan untuk Play Store).

## Catatan pembaruan
- v1.2: ikon memakai logo Masjid Al Uswah, alamat bawaan tertanam.
- v1.3: bar judul dihapus (tampilan menyatu dengan aplikasi), lonceng web disembunyikan, pengaturan adzan dibuka dari tautan "Pengaturan adzan" di kartu jadwal shalat atau tekan lama ikon aplikasi, shalawat tahrim sebelum adzan (butuh server v1.79.0).

- v1.4: nama aplikasi "Masjid Al-Uswah", halaman yang dibuka = Google Sites (https://sites.google.com/view/al-uswah/beranda), jadwal & audio tetap dari web app /exec (`url_api` di strings.xml). Lonceng dan Segarkan disembunyikan di semua tampilan (server v1.79.2).

- v1.5: notifikasi melayang (butuh server v1.80.0). Petugas Shalat Jum'at dan Idul Fitri/Adha (besok pukul 16.00, hari-H pagi), Tarawih (pukul 15.30), pemberi buka puasa (pukul 13.00), kegiatan (besok pukul 16.00, hari ini pukul 06.30), pengumuman aktif 7 hari terakhir, dan teks berjalan manual. Tiap informasi tampil sekali. Data diambil tiap 3 jam dari `?page=notifapi`. Tiap kelompok bisa dimatikan di Pengaturan adzan.

## Shalawat tahrim
Unggah berkas audio shalawat tahrim ke folder audio (Pengaturan TV) dengan nama memuat "tahrim" atau "tarhim" (jenisnya Shalawat). Aplikasi memilih berkas itu, atau shalawat pertama bila tidak ada yang bernama tahrim. Waktunya diatur di Pengaturan adzan (1–30 menit sebelum adzan).
- APK dari GitHub ditandatangani kunci debug yang berbeda tiap pembangunan. Hapus (uninstall) aplikasi lama sebelum memasang yang baru, kalau tidak pemasangan gagal.


## Pembaruan v1.7 (lihat juga PETUNJUK-GITHUB.md)
- Halaman langsung ke web app /exec (tanpa Google Sites); spanduk peringatan Apps Script disembunyikan di dalam aplikasi.
- Spanduk "Versi baru tersedia" di bawah aplikasi dan tombol "Periksa pembaruan" di halaman Notifikasi Adzan & Audio; tautan APK terbaru dari GitHub Releases.
- APK ditandatangani kunci tetap (GitHub Secrets) dan versionCode naik otomatis, sehingga pembaruan menimpa aplikasi lama.
- Ikon: logo masjid 60% dari kanvas ikon.

## v1.8 - satu pengaturan
- Semua pengaturan (adzan per waktu, volume, audio adzan dan Subuh, shalawat tahrim, lima jenis notifikasi, tema warna) ada di satu halaman web: Login > profil > **Notifikasi Adzan & Audio**. Menu "Pengaturan Aplikasi" dihapus.
- Tombol **Adzan** di bilah bawah (dan tekan lama ikon aplikasi) membuka halaman itu. Dialog pengaturan di aplikasi dan **Ganti alamat** dihapus.
- Halaman itu mendorong pengaturan ke aplikasi lewat jembatan JavaScript saat dibuka dan saat disimpan. Aplikasi memakai nilai terakhir yang diterima, jadi buka halaman itu sekali setelah memasang aplikasi.
- Di aplikasi, halaman itu juga memuat kartu "Aplikasi Android": tombol navigasi, segarkan jadwal, uji adzan, uji shalawat, izin latar belakang, dan periksa pembaruan.
- Pilihan audio kosong = otomatis (audio pertama dari server). Adzan Subuh kosong = sama dengan adzan umum.
- v1.8.x: pemeriksaan versi baru kini tiap kali aplikasi dibuka, paling sering sekali per 10 menit (sebelumnya 6 jam), sehingga spanduk update cepat muncul setelah rilis baru terbit.
- Bilah navigasi bawaan aplikasi (Kembali/Beranda/Menu/Adzan) kini mati secara bawaan karena menu bawah di beranda web sudah ada. Hidupkan lewat halaman Notifikasi Adzan & Audio > kartu Aplikasi Android > "Tampilkan bilah navigasi di bawah". Halaman itu tetap bisa dibuka dari menu profil (Login) atau dengan menekan lama ikon aplikasi > Pengaturan.
