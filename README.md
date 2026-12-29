<p align="center">
  <img src="assets/icon.png" width="128" alt="Ikon PingMeteor">
</p>

<h1 align="center">PingMeteor</h1>

<p align="center">
  Panel ping mikro mengambang + meteor transparan keliling tepi layar.<br>
  <em>Tiny floating ping panel + transparent meteors around your screen edges.</em>
</p>

<p align="center">
  <img src="assets/promo.png" width="300" alt="Ilustrasi tampilan PingMeteor">
</p>

## Bahasa Indonesia

PingMeteor adalah aplikasi Android ringan (APK ±82 KB, tanpa iklan) untuk
memantau ping tanpa membuka aplikasi lain:

- **Panel mikro mengambang**: globe kecil berputar + angka ms (mis. `34ms`),
  ukuran Super Mikro sampai Normal, bisa digeser, dikunci posisinya, dan
  diketuk untuk detail (target, metode, rata-rata/min/maks, loss, RAM proses).
- **1–20 meteor transparan** mengelilingi empat tepi layar searah jarum jam
  sebagai tanda ping berhasil; hilang sepenuhnya saat ping timeout/gagal.
  Jumlah, warna (preset + geseran hue), dan ketebalan 2/3/4 dp bisa diatur.
- Panel dan meteor punya **saklar terpisah** — salah satu bisa dimatikan.
- Ping asli **ICMP**, otomatis beralih ke **TCP** (diberi label jelas) bila
  ICMP terblokir, misalnya saat VPN aktif. Target bawaan `8.8.8.8`, bisa
  diganti; interval 1/2/5 detik.
- **Otomatis menyala** setelah HP booting/update, tile Quick Settings,
  notifikasi dengan tombol Berhenti, hemat baterai (animasi ±15 fps,
  berhenti saat layar mati).
- Tanpa akun, tanpa pelacakan, tanpa iklan. Satu-satunya lalu lintas jaringan
  adalah ping ke target yang kamu pilih.

Batas jujur: panel/meteor berada tepat **di bawah status bar** (aplikasi
biasa tidak bisa masuk ke status bar), dan sebagian ROM (mis. ColorOS) bisa
memblokir autostart sampai izin autostart/baterai diberikan manual.

### Instal

1. Unduh `PingMeteor.apk` dari halaman **Releases**.
2. Instal APK (izinkan instal dari browser/file manager bila diminta).
3. Buka PingMeteor, beri izin **Menampilkan di atas aplikasi lain**, lalu
   tekan **Mulai PingMeteor**.

Memperbarui dari versi lama (termasuk saat masih bernama Bozz): **jangan
hapus dulu — instal/timpa saja**, supaya pengaturan dan izin tetap tersimpan.

### Build dari sumber

Butuh JDK 17 dan Android SDK (build-tools 34.0.0, platform android-34):

```bash
KEYSTORE_PASS=kata-sandi-lokalmu ./build-manual.sh
./run-tests.sh
```

Hasil build ada di `release/PingMeteor.apk`. Keystore dibuat otomatis secara
lokal; **jangan pernah mengunggah file `.keystore` ke repositori**.

## English

PingMeteor is a lightweight Android app (APK ~82 KB, no ads) for watching
your ping without opening another app:

- **Tiny floating panel**: a small rotating globe + ms value (e.g. `34ms`),
  Super Micro to Normal sizes, draggable, lockable position, tap for details
  (target, method, avg/min/max, loss, process RAM).
- **1–20 transparent meteors** travel clockwise around all four screen edges
  while ping succeeds and disappear completely on timeout/failure. Count,
  color (presets + custom hue slider), and 2/3/4 dp thickness are adjustable.
- Panel and meteors have **independent switches** — either can be turned off.
- Real **ICMP** ping with automatic, clearly labeled **TCP** fallback when
  ICMP is blocked (e.g. under a VPN). Default target `8.8.8.8`, editable;
  1/2/5 second intervals.
- **Auto-start** after boot/update, Quick Settings tile, notification with a
  Stop button, battery-friendly (~15 fps animation, pauses when screen off).
- No account, no tracking, no ads. The only network traffic is the ping to
  the target you choose.

Honest limits: the panel/meteors sit just **below the status bar** (regular
apps cannot enter it), and some ROMs (e.g. ColorOS) may block auto-start
until autostart/battery permissions are granted manually.

### Install

1. Download `PingMeteor.apk` from **Releases**.
2. Install the APK (allow installs from your browser/file manager if asked).
3. Open PingMeteor, grant **Display over other apps**, then tap start.

Updating from an older version (including when it was called Bozz): **do not
uninstall first — install over it** so settings and permissions are kept.

### Build from source

Requires JDK 17 and the Android SDK (build-tools 34.0.0, platform android-34):

```bash
KEYSTORE_PASS=your-local-password ./build-manual.sh
./run-tests.sh
```

The APK is written to `release/PingMeteor.apk`. The keystore is generated
locally; **never upload a `.keystore` file to the repository**.

## Izin / Permissions

| Izin | Untuk apa / Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Ping ICMP/TCP ke target pilihanmu |
| `SYSTEM_ALERT_WINDOW` | Panel & meteor mengambang di atas aplikasi lain |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Ping tetap berjalan dengan notifikasi |
| `POST_NOTIFICATIONS` | Notifikasi status + tombol Berhenti |
| `RECEIVE_BOOT_COMPLETED` | Otomatis menyala setelah HP booting |
