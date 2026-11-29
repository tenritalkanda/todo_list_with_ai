# PRODUCT REQUIREMENTS DOCUMENT (PRD)
# Voice Command Shopping List

**Version:** 1.0  
**Status:** Initial Product Requirements  
**Platform:** Android Mobile Application  
**Target Language:** Bahasa Indonesia  
**Development Stage:** Minimum Viable Product (MVP)  
**Document Date:** 29 November 2026

---

## 1. Product Overview

Voice Command Shopping List merupakan aplikasi mobile yang memungkinkan pengguna mengelola daftar belanja menggunakan perintah suara dalam bahasa sehari-hari.

Aplikasi dirancang agar pengguna dapat menambahkan, melihat, mengubah, dan menghapus barang tanpa harus mengetik atau melakukan banyak interaksi pada layar.

Pengguna cukup menekan tombol mikrofon, menyampaikan perintah, dan aplikasi akan memahami maksudnya serta menjalankan tindakan yang sesuai.

Contoh perintah:

- "Masukkan buah jeruk ke dalam daftar belanja."
- "Tambahkan dua kilogram beras."
- "Ubah jumlah telur menjadi dua puluh butir."
- "Hapus susu dari daftar belanja."
- "Apa saja barang yang belum saya beli?"

Aplikasi mengutamakan kemudahan penggunaan, kecepatan respons, akurasi pengenalan suara, dan efisiensi biaya operasional.

## 2. Problem Statement

Pengelolaan daftar belanja melalui aplikasi konvensional masih mengharuskan pengguna mengetik nama barang, menentukan jumlah, dan melakukan beberapa tindakan manual.

Proses tersebut dapat mengganggu aktivitas pengguna, terutama ketika sedang memasak, berbelanja, atau melakukan pekerjaan lain.

Aplikasi ini berupaya menyelesaikan permasalahan tersebut melalui interaksi berbasis suara yang memungkinkan pengguna mengelola daftar belanja secara lebih praktis.

## 3. Product Objectives

Tujuan utama pengembangan aplikasi:

1. Memungkinkan pengguna mengelola daftar belanja menggunakan bahasa sehari-hari.
2. Mengurangi kebutuhan mengetik dan navigasi manual.
3. Menghasilkan transkripsi suara yang akurat dalam bahasa Indonesia.
4. Memahami maksud pengguna dan menerjemahkannya menjadi tindakan yang tepat.
5. Memberikan respons dengan waktu tunggu yang singkat.
6. Menekan biaya operasional penggunaan AI.
7. Menyediakan pengalaman penggunaan yang sederhana dan intuitif.

## 4. Target Users

Target pengguna utama adalah individu yang membutuhkan cara praktis untuk mencatat dan mengelola kebutuhan belanja.

Karakteristik pengguna:

- Menggunakan smartphone Android.
- Terbiasa berkomunikasi menggunakan bahasa Indonesia.
- Menginginkan pencatatan yang cepat.
- Tidak ingin mengetik setiap barang yang dibutuhkan.
- Membutuhkan aplikasi yang mudah digunakan tanpa proses pembelajaran yang rumit.

## 5. Core Features

### 5.1 Voice Input

Pengguna dapat memberikan instruksi melalui suara dengan menekan tombol mikrofon.

Kebutuhan fitur:

- Memulai dan menghentikan perekaman.
- Menampilkan indikator ketika aplikasi sedang merekam.
- Mendukung bahasa Indonesia.
- Menampilkan hasil transkripsi.
- Memberikan opsi pembatalan apabila pengguna tidak ingin melanjutkan perintah.

### 5.2 Natural Language Understanding

Aplikasi harus memahami instruksi yang disampaikan menggunakan bahasa sehari-hari.

Pengguna tidak perlu mengikuti format perintah tertentu.

Contoh:

"Eh, masukin jeruk dua kilo ke daftar belanja."

Sistem harus mampu memahami bahwa pengguna ingin menambahkan barang bernama jeruk dengan jumlah dua kilogram.

### 5.3 Shopping List Management

Aplikasi menyediakan empat operasi utama:

**Create**

Menambahkan barang ke daftar belanja.

Contoh: "Tambahkan beras lima kilogram."

**Read**

Melihat isi daftar belanja.

Contoh: "Apa saja yang harus saya beli?"

**Update**

Mengubah informasi barang yang sudah tercatat.

Contoh: "Ubah jumlah beras menjadi sepuluh kilogram."

**Delete**

Menghapus barang dari daftar belanja.

Contoh: "Hapus beras dari daftar belanja."

### 5.4 Multiple Item Recognition

Pengguna dapat menyebutkan beberapa barang dalam satu instruksi.

Contoh:

"Tambahkan beras lima kilo, telur satu rak, minyak dua liter, dan gula satu kilo."

Sistem harus mampu mengenali setiap barang beserta jumlah dan satuannya.

### 5.5 Contextual Commands

Aplikasi harus mampu memahami perintah lanjutan yang merujuk pada informasi sebelumnya.

Contoh:

Pengguna: "Tambahkan jeruk dua kilogram."

Pengguna: "Ubah jadi tiga kilogram."

Sistem harus memahami bahwa perubahan tersebut merujuk pada barang jeruk yang sebelumnya ditambahkan.

Jika konteks tidak jelas, aplikasi harus meminta klarifikasi.

### 5.6 Confirmation and Feedback

Setelah menjalankan perintah, aplikasi memberikan konfirmasi kepada pengguna.

Contoh:

"Jeruk berhasil ditambahkan ke daftar belanja."

Konfirmasi dapat disampaikan melalui teks. Dukungan respons suara menjadi fitur pengembangan berikutnya.

### 5.7 Daftar Tugas

Aplikasi menyediakan tab Tugas terpisah dari daftar belanja. Pengguna dapat membuat banyak daftar tugas (misalnya "Kerjaan" dan "Rumah Tangga"), masing-masing dengan judul dan foto cover opsional.

Di dalam setiap daftar, tugas memiliki judul, foto opsional, dan status selesai/belum. Tugas dapat ditandai selesai, diubah, dan dihapus — sama seperti barang belanja.

Perintah suara dan teks di tab ini dipahami AI dengan konteks tugas, bukan belanja. Konteks mengikuti layar yang sedang terbuka: di halaman overview perintah berlaku untuk daftar, di halaman detail perintah berlaku untuk tugas di dalam daftar tersebut.

Contoh: "Tambah daftar kerjaan", lalu di dalamnya "tambah tugas balas email klien", "tandai balas email sudah selesai".

### 5.8 Foto Referensi

Barang belanja, daftar tugas, dan tugas dapat memiliki foto referensi — misalnya foto kemasan coklat yang dimaksud, atau foto situasi yang ingin dikerjakan.

Foto diambil dari kamera atau galeri, dikompresi di perangkat, dan disimpan di penyimpanan privat aplikasi. Foto ikut dalam file backup sehingga tidak hilang saat pindah perangkat.

## 6. Main User Journey

Alur penggunaan utama aplikasi:

1. Pengguna membuka aplikasi.
2. Pengguna menekan tombol mikrofon.
3. Pengguna menyampaikan perintah.
4. Aplikasi merekam dan mengirimkan audio untuk diproses.
5. Sistem mengubah audio menjadi teks.
6. Sistem memahami maksud perintah.
7. Sistem menjalankan tindakan yang sesuai.
8. Daftar belanja diperbarui.
9. Aplikasi menampilkan hasil kepada pengguna.

Proses tersebut harus berlangsung secara sederhana tanpa mengharuskan pengguna berpindah halaman.

## 7. MVP Scope

Pengembangan tahap pertama difokuskan pada fungsi inti.

| Fitur | Prioritas |
|---|---|
| Input perintah melalui suara | Wajib |
| Pengenalan bahasa Indonesia | Wajib |
| Transkripsi suara menjadi teks | Wajib |
| Memahami maksud perintah | Wajib |
| Menambahkan barang | Wajib |
| Melihat daftar belanja | Wajib |
| Mengubah barang | Wajib |
| Menghapus barang | Wajib |
| Menambahkan beberapa barang sekaligus | Wajib |
| Memahami perintah lanjutan | Wajib |
| Konfirmasi hasil tindakan | Wajib |
| Daftar tugas multi-daftar dengan status selesai | Wajib |
| Foto referensi pada barang, daftar tugas, dan tugas | Wajib |
| Input melalui keyboard | Pendukung |
| Respons suara | Pengembangan berikutnya |
| Aktivasi melalui wake word | Pengembangan berikutnya |
| Percakapan AI berkelanjutan | Pengembangan berikutnya |

## 8. AI Capabilities

Aplikasi memanfaatkan dua kemampuan AI yang memiliki fungsi berbeda.

**Speech-to-Text**

Bertanggung jawab mengubah rekaman suara pengguna menjadi teks.

GPT-Transcribe menjadi kandidat utama yang akan dievaluasi untuk kebutuhan transkripsi bahasa Indonesia.

**Natural Language Understanding**

Bertanggung jawab memahami teks hasil transkripsi, mengidentifikasi maksud pengguna, dan menentukan tindakan yang harus dilakukan.

Model GPT yang ekonomis menjadi kandidat untuk fungsi ini.

Pemilihan model akhir tetap mempertimbangkan hasil pengujian akurasi, latensi, dan biaya.

## 9. Product Performance Requirements

Aplikasi harus memenuhi target kinerja berikut. Angka ini merupakan sasaran pengembangan awal, bukan hasil pengujian aktual.

| Indikator | Target |
|---|---|
| Akurasi eksekusi perintah | Minimal 95% |
| Waktu respons median | Maksimal 2 detik |
| Waktu respons pada kondisi normal | Maksimal 3 detik |
| Waktu respons pada kondisi lambat | Maksimal 6 detik |
| Dukungan bahasa | Bahasa Indonesia |
| Keberhasilan operasi CRUD | 100% pada skenario pengujian valid |

Waktu respons dihitung sejak pengguna selesai berbicara hingga perubahan berhasil ditampilkan pada aplikasi.

Akurasi eksekusi perintah mengacu pada keberhasilan sistem memahami dan menjalankan tindakan yang dimaksud pengguna, bukan sekadar ketepatan transkripsi setiap kata.

## 10. Cost Efficiency

Efisiensi biaya merupakan salah satu pertimbangan utama produk.

Aplikasi dirancang menggunakan pendekatan pemrosesan suara dan pemahaman teks secara terpisah.

Pertimbangan utama:

- Menghindari penggunaan model percakapan suara real-time apabila tidak diperlukan.
- Menggunakan layanan transkripsi berdasarkan durasi audio.
- Menggunakan model pemahaman instruksi yang ekonomis.
- Menghindari pemanggilan AI berulang yang tidak diperlukan.
- Memantau biaya penggunaan berdasarkan jumlah perintah pengguna.

Targetnya adalah menghasilkan pengalaman berbasis suara dengan biaya operasional yang tetap rendah.

## 11. Security and User Privacy

Aplikasi harus memperhatikan keamanan dan privasi pengguna.

Persyaratan:

1. Rekaman suara hanya digunakan untuk memproses perintah pengguna.
2. Informasi pribadi pengguna tidak boleh digunakan di luar kebutuhan aplikasi.
3. Pengelolaan data harus dilakukan secara aman.
4. Pengguna memiliki kendali untuk membatalkan rekaman.
5. Akses dan perubahan daftar belanja harus dibatasi pada pengguna yang berwenang.
6. Penghapusan data harus dilakukan berdasarkan instruksi pengguna.

## 12. Error Handling

Aplikasi harus mampu menangani kondisi berikut:

- Suara tidak berhasil dikenali.
- Rekaman terlalu pendek atau tidak berisi ucapan.
- Perintah tidak dapat dipahami.
- Terdapat lebih dari satu kemungkinan barang yang dimaksud.
- Koneksi internet terputus.
- Layanan AI mengalami gangguan.
- Barang yang akan diubah atau dihapus tidak ditemukan.

Ketika terjadi kesalahan, aplikasi harus memberikan informasi yang mudah dipahami dan menyediakan kesempatan bagi pengguna untuk mencoba kembali.

Sistem tidak boleh melakukan perubahan data apabila maksud pengguna belum dapat dipastikan.

## 13. Acceptance Criteria

MVP dapat dinyatakan memenuhi kebutuhan produk apabila:

1. Pengguna dapat menambahkan barang menggunakan perintah suara bahasa Indonesia.
2. Pengguna dapat melihat seluruh daftar belanja melalui perintah suara.
3. Pengguna dapat mengubah nama, jumlah, dan satuan barang.
4. Pengguna dapat menghapus barang berdasarkan instruksi.
5. Pengguna dapat menyebutkan beberapa barang dalam satu perintah.
6. Sistem mampu memahami perintah lanjutan yang memiliki konteks jelas.
7. Sistem dapat meminta klarifikasi ketika instruksi ambigu.
8. Aplikasi memberikan konfirmasi setelah tindakan berhasil.
9. Data yang ditampilkan sesuai dengan perubahan yang dilakukan.
10. Aplikasi memenuhi target akurasi dan latensi yang ditetapkan setelah pengujian.

## 14. Future Development

Setelah MVP berhasil dikembangkan dan diuji, aplikasi dapat diperluas dengan fitur berikut:

**Phase 2: Enhanced Voice Experience**
- Respons suara dari aplikasi.
- Interaksi suara yang lebih natural.
- Aktivasi tanpa menekan tombol mikrofon.
- Dukungan bahasa tambahan.

**Phase 3: Advanced Shopping Management**
- Pengelompokan barang berdasarkan kategori.
- Riwayat belanja.
- Pencatatan harga barang.
- Perhitungan estimasi total belanja.
- Pengelolaan anggaran belanja.

**Phase 4: Advanced Task Management**
- Deadline, prioritas, dan catatan pada tugas.
- Beberapa foto per barang atau tugas.
- Pengingat untuk tugas yang belum selesai.

**Phase 5: Intelligent Shopping Assistant**
- Rekomendasi kebutuhan belanja.
- Pengingat barang yang perlu dibeli.
- Analisis pola belanja.
- Rekomendasi berdasarkan riwayat pembelian.

## 15. Product Success Metrics

Keberhasilan produk akan dievaluasi berdasarkan:

- Persentase keberhasilan eksekusi perintah suara.
- Tingkat kesalahan transkripsi.
- Rata-rata waktu respons aplikasi.
- Biaya rata-rata per perintah.
- Jumlah perintah yang berhasil diselesaikan tanpa koreksi.
- Tingkat penggunaan fitur suara.
- Tingkat kepuasan pengguna.

## 16. Product Definition of Done

MVP dianggap selesai apabila pengguna dapat mengelola daftar belanja dari awal hingga akhir menggunakan perintah suara bahasa Indonesia.

Pengguna cukup berbicara, sistem memahami maksudnya, tindakan dijalankan, dan hasilnya langsung terlihat pada aplikasi.

**Prinsip utama produk: Speak, Understand, Execute.**

Aplikasi tidak bertujuan menjadi chatbot percakapan umum. Aplikasi berfokus pada eksekusi perintah yang praktis, cepat, akurat, dan ekonomis.