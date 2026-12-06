# Jangan Ketahuan Mencontek (Fabric 1.21.11)

Mod sisi-server: pemain tidak wajib memasang mod di klien. Server butuh Fabric Loader + Fabric API 0.141.1+1.21.11.

## Cara main
1. `/contek buat` (pembuat lobi), teman ketik `/contek gabung`.
2. `/contek mulai` (pembuat). Ruang ujian dibangun otomatis di langit (y=200) dan semua peserta diteleport.
3. Mapel dan tingkat guru diacak (Medium paling sering). Kertas 45-50 soal dibagikan.
4. Klik kanan **Kertas** untuk menjawab (klik kiri maju A-B-C-D, klik kanan mundur).
5. **HP**: foto soal lalu cari jawaban ~5 detik, membuka 2 jawaban per foto.
6. **Peluit**: memancing guru ke mejamu (kamu yang dicurigai).
7. **Q** pada Kertas = melempar ke teman. Teman klik kanan untuk melihat dan menyalin jawaban. Ketahuan guru = keduanya mengulang.
8. Meteran kecurigaan 100% = ujian diulang + 1 pelanggaran. Pelanggaran ke-3 = dikeluarkan, nilai 0.
9. Klik tombol hijau di kertas untuk mengumpulkan, atau tunggu waktu habis.

Perintah lain: `/contek batal`, `/contek bantuan`.

## Pengaturan
Semua ada di bagian atas `Game.java` (lama ujian, cooldown peluit, detik loading HP, jumlah jawaban per foto)
dan `Difficulty.java` (peluang, kecepatan, jarak, sudut pandang, laju curiga guru).
Bank soal ada di `Questions.java`.

## Build
Push ke GitHub, workflow `.github/workflows/build.yml` menghasilkan jar di tab Actions (artifact `mod-jar`).
Ambil jar tanpa `-sources`.
