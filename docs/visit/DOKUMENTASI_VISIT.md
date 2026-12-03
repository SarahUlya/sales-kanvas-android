# DOKUMENTASI MODUL VISIT
## Aplikasi Android Sales Kanvas

## 1. Pendahuluan

Dokumentasi ini berisi hasil implementasi dan pengujian modul Visit pada aplikasi Android Sales Kanvas.

Modul Visit digunakan untuk mengelola data kunjungan sales ke outlet, mulai dari menambahkan kunjungan, melihat daftar kunjungan, melihat detail, hingga memperbarui status kunjungan.

Implementasi juga mencakup dukungan penyimpanan lokal dan sinkronisasi data ketika koneksi ke backend tersedia kembali.

## 2. Tampilan Antarmuka Aplikasi

### 2.1 Dashboard

Dashboard merupakan halaman utama aplikasi yang menyediakan akses menuju modul Sales Kanvas.

**Dashboard Light Mode**

![Dashboard Light](ss/dashboard_light.png)

**Dashboard Dark Mode**

![Dashboard Dark](ss/dashboard_dark.png)

### 2.2 Menu Sales Kanvas

Menu Sales Kanvas menyediakan akses ke beberapa fitur, termasuk modul Visit.

**Menu Sales Kanvas Light Mode**

![Menu Sales Kanvas Light](ss/menu_kanvas_light.png)

**Menu Sales Kanvas Dark Mode**

![Menu Sales Kanvas Dark](ss/menu_kanvas_dark.png)

### 2.3 Daftar Visit

Halaman daftar Visit menampilkan data kunjungan yang tersimpan, termasuk outlet, wilayah, tanggal, catatan, dan status kunjungan.

**Daftar Visit Light Mode**

![Daftar Visit Light](ss/list_visit_light.png)

**Daftar Visit Dark Mode**

![Daftar Visit Dark](ss/list_visit_dark.png)

### 2.4 Detail Visit

Halaman Detail Visit menampilkan informasi kunjungan serta menyediakan pilihan untuk memperbarui status kunjungan.

**Detail Visit Light Mode**

![Detail Visit Light](ss/detail_visit_light.png)

**Detail Visit Dark Mode**

![Detail Visit Dark](ss/detail_visit_dark.png)

### 2.5 Form Tambah Visit

Form Tambah Visit digunakan untuk memasukkan data kunjungan baru, meliputi outlet, tanggal, dan catatan opsional.

**Form Tambah Visit Light Mode**

![Form Visit Light](ss/tambah_visit_light.png)

**Form Tambah Visit Dark Mode**

![Form Visit Dark](ss/tambah_visit_dark.png)

## 3. Pengujian Fungsional dan Offline

### 3.1 Pengujian Detail Visit Ketika Backend Tidak Tersedia

Ketika backend tidak dapat dihubungi, aplikasi tetap dapat menampilkan data Visit yang tersimpan secara lokal di perangkat. Aplikasi memberikan pemberitahuan bahwa data ditampilkan dari penyimpanan lokal.

![Detail Visit Backend Offline](ss/detail_visit_BE_off.png)

### 3.2 Pengujian Daftar Visit Ketika Backend Tidak Tersedia

Halaman daftar Visit tetap dapat menampilkan data lokal meskipun koneksi ke backend bermasalah.

![Daftar Visit Backend Offline](ss/list_visit_BE_off.png)

### 3.3 Pengujian Tambah Visit Ketika Backend Tidak Tersedia

Form Tambah Visit tetap dapat digunakan dengan pilihan outlet yang tersedia dari data lokal. Data kunjungan akan dimasukkan ke antrean untuk dikirim ketika koneksi tersedia kembali.

![Tambah Visit Backend Offline](ss/tambah_visit_BE_off.png)

### 3.4 Pengujian Perubahan Status Visit

Pengujian dilakukan dengan memperbarui status kunjungan melalui halaman Detail Visit.

![Perubahan Status Visit](ss/detail_visit_terupdate.png)

### 3.5 Pengujian Antrean Sinkronisasi

Ketika status kunjungan diperbarui saat backend tidak tersedia, perubahan disimpan secara lokal dan ditandai sebagai menunggu sinkronisasi.

![Visit Menunggu Sinkronisasi](ss/visit_alert_menunggu_sinkron.png)

### 3.6 Pengujian Sinkronisasi Setelah Backend Aktif

Setelah backend kembali aktif, aplikasi menjalankan proses sinkronisasi terhadap data yang sebelumnya masuk antrean. Perubahan status Visit yang berhasil dikirim akan diperbarui sesuai respons backend.

![Visit Setelah Sinkronisasi](ss/visit_sinkron_terupdate.png)

## 4. Kesimpulan

Berdasarkan implementasi dan pengujian yang telah dilakukan, modul Visit pada aplikasi Android Sales Kanvas telah mendukung:

1. Penambahan data kunjungan.
2. Penampilan daftar dan detail kunjungan.
3. Pembaruan status kunjungan.
4. Penyimpanan data secara lokal ketika backend tidak tersedia.
5. Pengelolaan antrean sinkronisasi.
6. Pengiriman ulang data ketika koneksi ke backend tersedia kembali.
7. Penanganan data yang gagal dikirim melalui informasi kesalahan dan fitur pembuangan antrean.

Selain itu, tampilan modul Visit telah mendukung Light Mode dan Dark Mode.
## TEST GAMBAR

<img src="./ss/dashboard_light.png" alt="Test Dashboard" width="300">