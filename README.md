# BRANGKAS-INGATAN

Brankas dokumen pribadi untuk Android: simpan KTP, KK, SIM, STNK, BPKB, dan dokumen penting lain — **offline**, foto **terenkripsi AES-GCM** dengan kunci di Android Keystore, plus pengingat masa berlaku.

Tidak ada akun, tidak ada iklan, **tidak ada izin INTERNET** di manifest.

[**Unduh APK (rilis)**](https://github.com/apipsee/BRANGKAS-INGATAN/releases/latest) · package `id.brangkas.ingatan` · minSdk 24

## Konsep

Dokumen penting (KTP, SIM, STNK, BPKB, paspor, akta) punya masa berlaku dan sering lupa diperpanjang. Aplikasi ini menyimpan salinan digitalnya di dalam perangkat, lalu menghitung sisa masa berlaku dan menandai yang mendekati kedaluwarsa.

Konsep "brangkas + ingatan":
- **Brangkas** → data tersimpan lokal, foto dienkripsi, tidak sinkron ke server.
- **Ingatan** → setiap dokumen punya tanggal berlaku; label status tampil di daftar (s/d tanggal, "n hari lagi", "Kedaluwarsa").

Tiga hal yang dioptimalkan: cepat dicatat (5 field), mudah dilihat statusnya, aman karena tidak ada permukaan jaringan sama sekali.

## Tampilan

- Tema **gelap dan terang**, ikon matahari/bulan di header (pilihan tersimpan).
- Palet **ungu · hitam · putih** yang konsisten di kedua tema.
- **Modern minimalis**: fitur diwakili ikon kotak (tile), baris daftar datar, spacing lega.
- **Liquid glass** hanya di dua tempat yang aman: latar belakang dan kartu hero. Field input, tombol, dan dialog tetap solid supaya teks selalu jelas (diminta eksplisit).

| Gelap | Terang |
| --- | --- |
| ![Beranda tema gelap](docs/screenshots/home-dark.png) | ![Beranda tema terang](docs/screenshots/home-light.png) |

## Fitur

| Ikon | Fungsi |
| --- | --- |
| Tanda tambah | Tambah dokumen (nama, jenis, nomor, masa berlaku, catatan, foto) |
| Dokumen | Filter semua dokumen |
| Jam | Filter dokumen yang kedaluwarsa dalam 30 hari |
| Segitiga | Filter dokumen yang sudah kedaluwarsa |

- Jenis dokumen: KTP, KK, SIM, STNK, BPKB, Paspor, Akta, Lainnya.
- Foto dokumen dikompres (sisi maks 1600 px, JPEG 85) lalu dienkripsi **AES-GCM 256** dengan kunci non-exportable di Android Keystore; file `.enc` disimpan di penyimpanan internal aplikasi.
- Tanggal masa berlaku opsional; status dihitung saat daftar dibangun (`<= 30` hari → mendekati, `< 0` → kedaluwarsa).
- Ubah dan hapus dokumen; hapus ikut membuang file foto terenkripsi.
- Menu → Tentang aplikasi.

## Keamanan & privasi

- `android:allowBackup="false"`, tanpa izin INTERNET, tanpa layanan Google.
- Enkripsi: `AES/GCM/NoPadding`, IV acak per file (12 byte, disimpan di depan ciphertext).
- Kunci tidak pernah keluar dari Android Keystore; tidak ada password yang bisa bocor.
- Database (`brangkas.db`) menyimpan metadata dokumen terenkripsi-at-rest oleh sandbox aplikasi, bukan oleh kode; foto dilindungi enkripsi eksplisit.

## Arsitektur

```
app/src/main/java/id/brangkas/ingatan/
  MainActivity.java   daftar, filter, form, detail, tema
  Vault.java          SQLite + enkripsi foto (AES-GCM, Android Keystore)
  Ui.java             palet, drawable (solid & liquid glass), tombol, dialog
  Doc.java            model dokumen
app/src/main/res/
  drawable/           ikon vektor (doc, clock, warn, add, sun, moon, menu)
  mipmap-*/           ikon peluncur
  values/             strings.xml, colors.xml, themes.xml
app/src/main/assets/fonts/  Righteous (judul)
```

## Build

Prasyarat: JDK 17, Android SDK 35, minSdk 24.

```bash
./gradlew assembleDebug          # APK debug: app/build/outputs/apk/debug/
./gradlew assembleRelease        # APK rilis bertanda tangan: app/build/outputs/apk/release/
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Rilis memakai keystore sendiri di `keys/` (tidak ikut repo, ada di `.gitignore`):

```
keys/keystore.properties   storeFile, storePassword, keyAlias, keyPassword
keys/brangkas-release.jks  kunci tanda tangan, berlaku 10000 hari
```

Tanpa `keys/keystore.properties`, `assembleRelease` tetap jalan tetapi APK tidak bertanda tangan. Simpan folder `keys/` di tempat aman — update versi berikutnya wajib memakai keystore yang sama.

## Status pengujian

Diuji pada emulator Android API 34 (1080x2340): tambah dokumen, tanggal berlaku (status "4 hari lagi"), pilih foto dari pemilih sistem, enkripsi (file `.enc` bukan JPEG — header tersamar), foto tampil di detail, ubah, hapus (database + file foto bersih), ganti tema dan persistensi setelah relaunch. `./gradlew assembleDebug lintDebug` bersih.
