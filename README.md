<div align="center">

# AulyMusic

**Musikmu, dengan pengalaman mendengarkan yang lebih lengkap.**

Pemutar musik Android dengan lirik tersinkron, library, playlist, unduhan offline, dan fitur mendengarkan bersama.

[Unduh APK terbaru](https://github.com/nztools-rehan/Aulymusiic/releases/latest) · [Source Code](https://github.com/nztools-rehan/Aulymusiic)

</div>

---

## Tentang AulyMusic

AulyMusic adalah proyek pemutar musik yang dikembangkan dari [Auralis](https://github.com/Shreyanshh071/Auralis). Tampilan dan identitas aplikasi disesuaikan menjadi AulyMusic, sementara fitur inti dari proyek sumber dipertahankan dan akan dikembangkan secara bertahap.

## Fitur

- **Pemutaran musik** dengan antrean, kontrol layar kunci, dan pemutaran latar belakang.
- **Lirik tersinkron** dengan animasi, terjemahan, dan dukungan berbagai penyedia lirik.
- **Pencarian dan penjelajahan musik** untuk menemukan lagu, album, dan artis.
- **Library dan playlist** untuk menyimpan serta mengatur musik.
- **Unduhan dan cache offline** untuk mendengarkan saat tidak terhubung.
- **Listen Together** untuk mendengarkan musik bersama teman.
- **Statistik mendengarkan** untuk melihat lagu dan artis yang sering diputar.
- **Pengaturan audio** termasuk equalizer dan efek suara yang tersedia di perangkat.
- **Tema dan tampilan pemutar** yang dapat disesuaikan.

> Ketersediaan beberapa fitur bergantung pada layanan, konfigurasi, dan dukungan perangkat.

## Build Android

Aplikasi menggunakan Gradle dan Kotlin. Build otomatis dapat dijalankan melalui GitHub Actions pada tab **Actions** di repository ini. APK yang berhasil dibangun akan dipublikasikan melalui tab **Releases**.

## Catatan

AulyMusic masih menggunakan beberapa komponen internal dan identitas package dari proyek sumber agar migrasi branding tidak merusak kompatibilitas aplikasi, integrasi, maupun data lokal yang sudah ada.

## Credits & License

AulyMusic merupakan fork dan hasil modifikasi dari [Auralis oleh Shreyanshh071](https://github.com/Shreyanshh071/Auralis). Terima kasih kepada pembuat asli dan para kontributor atas fondasi proyek, fitur, serta kerja keras mereka.

Proyek sumber menggunakan lisensi **GNU General Public License v3.0**. Lihat file [LICENSE](LICENSE) untuk ketentuan lisensi.


## Build APK

APK release dibuat otomatis oleh GitHub Actions melalui workflow `.github/workflows/build.yml` setiap ada push ke branch `main` atau `remove-login-discord-local-library`.

1. Buka tab **Actions** di repository.
2. Pilih workflow **Build AulyMusic APK**.
3. Buka run terbaru yang berstatus berhasil.
4. Unduh artifact **AulyMusic-release** untuk mendapatkan APK.

Aplikasi berjalan tanpa akun AulyMusic. Playlist, favorit, lagu disukai, dan riwayat pemutaran disimpan di perangkat.
