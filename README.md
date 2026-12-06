# Jangan Ketahuan Mencontek v2 (Fabric 1.21.11)

Server butuh Fabric Loader + Fabric API 0.141.1+1.21.11. Ujian hanya jalan di Overworld.

## Model 3D (HP, Peluit, Kertas, Kursi, Meja)
Gelembung LJK memakai item kertas yang di-override lewat `assets/minecraft/items/paper.json`.
Modelnya ada di `src/main/resources/assets/contek` (ikut masuk ke dalam jar) dan juga di `JKM-ResourcePack.zip`.
Pemain harus punya model itu di klien, dengan salah satu cara:
1. Pasang jar mod ini di klien Fabric (assets ikut terbawa), atau
2. Pasang `JKM-ResourcePack.zip` sebagai resource pack (atau pasang di server lewat `resource-pack=` di server.properties).
Kalau belum bisa, set `USE_CUSTOM_MODELS = false` di `Game.java`: item dan meja jadi tampilan vanilla.

## Cara main
1. `/contek buat`, teman `/contek gabung`, lalu `/contek mulai`.
2. Semua duduk di kursi dan tidak bisa berdiri (Shift langsung didudukkan lagi).
3. Klik kanan **LJK** (Lembar Jawaban Pilihan Ganda, tanpa teks soal): klik gelembung a-e untuk mengarsir,
   klik lagi untuk menghapus, atau arahkan kursor ke sebuah baris lalu tekan angka 1-5. 6 nomor per halaman,
   ganti halaman dengan panah (klik kanan = loncat 3 halaman). Kunci jawaban diacak, jadi kamu harus mencontek.
   **HP**: foto lalu cari jawaban 5 detik, 2 jawaban per foto.
   **Peluit**: memancing guru ke mejamu. **Q** pada kertas: melempar ke teman.
4. Dengarkan langkah guru (guru Galak berjalan diam-diam). Guru menoleh kiri-kanan, dan sesekali "sibuk"
   (nama di atas kepalanya berubah): saat itu dia tidak melihat apa-apa.
5. Meteran penuh = ujian diulang + 1 pelanggaran. Pelanggaran ke-3 = dikeluarkan, nilai 0.

## Tuning
- `Game.java`: lama ujian, cooldown peluit, detik loading HP, jawaban per foto, USE_CUSTOM_MODELS.
- `Props.java`: `SEAT_STAND_Y` (tinggi duduk) dan `CHAIR_YAW` (arah sandaran kursi).
- `Difficulty.java`: kecepatan, jarak, sudut pandang, volume langkah, frekuensi guru sibuk.

## Menyetel posisi kursi dan meja langsung di game
`/contek posisi` menampilkan nilai saat ini. `/contek atur <nama> <nilai>` mengubahnya seketika (props dibangun ulang):
`tinggi_duduk`, `arah_duduk`, `arah_kursi`, `kursi_x`, `kursi_z`, `meja_x`, `meja_z`, `arah_meja`.
Contoh: `/contek atur arah_kursi 180`. Kalau sudah pas, nilai default bisa diganti di bagian atas `Props.java`.

## Kalau item tidak muncul
Item dibagikan lewat API (bukan command). Kalau tetap kosong, kirim potongan log server yang memuat kata "contek".
