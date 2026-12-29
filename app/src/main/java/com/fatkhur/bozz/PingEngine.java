package com.fatkhur.bozz;

import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mesin ping aplikasi Ping. Tanpa dependensi Android supaya bisa diuji di JVM.
 *
 * Tiga mode pengukuran:
 * - Otomatis (anti-timeout VPN): coba ICMP asli dulu; bila gagal/timeout
 *   beruntun (mis. server VPN memblokir ICMP), otomatis beralih ke TCP
 *   connect yang diteruskan VPN seperti lalu lintas aplikasi biasa, lalu
 *   menetap di TCP selama sesi itu agar tidak bolak-balik (anti-flapping).
 *   Statistik direset saat metode berganti supaya angka ICMP dan TCP
 *   tidak tercampur.
 * - ICMP saja: ping ICMP asli lewat /system/bin/ping, tanpa fallback.
 * - TCP saja: TCP connect timing.
 * Hasil TCP selalu ditandai "TCP", tidak pernah diklaim sebagai ICMP.
 */
public final class PingEngine {

    public static final String METHOD_ICMP = "ICMP";
    public static final String METHOD_TCP = "TCP";

    public static final String MODE_AUTO = "auto";
    public static final String MODE_ICMP = "icmp";
    public static final String MODE_TCP = "tcp";

    /** Kegagalan ICMP beruntun sebelum mode Otomatis beralih ke TCP. */
    public static final int AUTO_FAIL_THRESHOLD = 3;

    public static String normalizeMode(String mode) {
        if (MODE_ICMP.equals(mode) || MODE_TCP.equals(mode)) return mode;
        return MODE_AUTO;
    }

    public static String modeLabel(String mode) {
        if (MODE_ICMP.equals(mode)) return "ICMP saja";
        if (MODE_TCP.equals(mode)) return "TCP saja";
        return "Otomatis (anti-timeout VPN)";
    }

    private static final Pattern TIME_PATTERN =
            Pattern.compile("time\\s*([=<])\\s*([0-9]+(?:\\.[0-9]+)?)\\s*ms",
                    Pattern.CASE_INSENSITIVE);

    private PingEngine() {
    }

    /** Hasil satu kali ping. */
    public static final class Result {
        public final boolean success;
        public final double ms;        // -1 bila gagal
        public final String method;    // ICMP atau TCP
        public final String error;     // null bila sukses
        public final int port;         // port TCP, 0 untuk ICMP

        public Result(boolean success, double ms, String method, String error) {
            this(success, ms, method, error, 0);
        }

        public Result(boolean success, double ms, String method, String error, int port) {
            this.success = success;
            this.ms = ms;
            this.method = method;
            this.error = error;
            this.port = port;
        }

        /** Label metode untuk panel, mis. "ICMP" atau "TCP:53". */
        public String methodLabel() {
            if (METHOD_TCP.equals(method) && port > 0) return "TCP:" + port;
            return method;
        }

        public String display() {
            if (success) {
                return formatMs(ms) + " ms";
            }
            return error == null ? "gagal" : error;
        }
    }

    /** Statistik berjalan: terkirim, diterima, rata-rata, min, maks, loss. */
    public static final class Stats {
        private int sent;
        private int received;
        private double sum;
        private double min = Double.POSITIVE_INFINITY;
        private double max = Double.NEGATIVE_INFINITY;

        public synchronized void add(Result r) {
            sent++;
            if (r.success) {
                received++;
                sum += r.ms;
                if (r.ms < min) min = r.ms;
                if (r.ms > max) max = r.ms;
            }
        }

        public synchronized void reset() {
            sent = 0;
            received = 0;
            sum = 0;
            min = Double.POSITIVE_INFINITY;
            max = Double.NEGATIVE_INFINITY;
        }

        public synchronized int sent() { return sent; }
        public synchronized int received() { return received; }

        public synchronized double avg() {
            return received == 0 ? -1 : sum / received;
        }

        public synchronized double min() {
            return received == 0 ? -1 : min;
        }

        public synchronized double max() {
            return received == 0 ? -1 : max;
        }

        public synchronized double lossPercent() {
            return sent == 0 ? 0 : (sent - received) * 100.0 / sent;
        }

        public synchronized String summary() {
            if (sent == 0) {
                return "Belum ada data";
            }
            StringBuilder sb = new StringBuilder(64);
            if (received == 0) {
                sb.append("Rata-rata — • Min — • Maks —");
            } else {
                sb.append("Rata-rata ").append(formatMs(avg()))
                        .append(" ms • Min ").append(formatMs(min()))
                        .append(" • Maks ").append(formatMs(max()));
            }
            sb.append(" • Loss ").append(Math.round(lossPercent()))
                    .append("% (").append(sent - received)
                    .append('/').append(sent).append(')');
            return sb.toString();
        }
    }

    /**
     * Satu sesi pengukuran dengan mode tetap. Mode Otomatis mulai dari ICMP;
     * setelah AUTO_FAIL_THRESHOLD kegagalan beruntun (atau ICMP ditolak
     * sistem/tidak tersedia) ia beralih ke TCP dan menetap di sana selama
     * sesi — tidak kembali ke ICMP di tengah sesi supaya tidak flapping
     * saat VPN menyala/mati. Sesi baru (Mulai/Terapkan lagi) mulai dari
     * ICMP lagi. Statistik direset tepat saat metode berganti.
     */
    public static final class Session {
        private final String mode;
        private String currentMethod;
        private int consecutiveFailures;
        private boolean switchedToTcp;
        private final Stats stats = new Stats();

        public Session(String mode) {
            this.mode = normalizeMode(mode);
            this.currentMethod = MODE_TCP.equals(this.mode) ? METHOD_TCP : METHOD_ICMP;
        }

        public String mode() { return mode; }
        public String currentMethod() { return currentMethod; }
        public boolean switchedToTcp() { return switchedToTcp; }
        public Stats stats() { return stats; }

        /** Ping sekali dengan metode sesi saat ini, lalu catat hasilnya. */
        public Result ping(String target, int timeoutMs) {
            Result r = METHOD_TCP.equals(currentMethod)
                    ? tcpPing(target, timeoutMs)
                    : icmpPing(target, timeoutMs);
            record(r);
            return r;
        }

        /**
         * Catat hasil ke statistik dan putuskan pergantian metode.
         * Mengembalikan true bila metode baru saja berganti ke TCP
         * (statistik sudah direset, siap untuk angka TCP saja).
         */
        public boolean record(Result r) {
            stats.add(r);
            if (!MODE_AUTO.equals(mode) || !METHOD_ICMP.equals(currentMethod)) {
                return false;
            }
            if (r.success) {
                consecutiveFailures = 0;
                return false;
            }
            consecutiveFailures++;
            boolean systemic = "ICMP ditolak sistem".equals(r.error)
                    || "ICMP tidak tersedia".equals(r.error);
            if (systemic || consecutiveFailures >= AUTO_FAIL_THRESHOLD) {
                currentMethod = METHOD_TCP;
                switchedToTcp = true;
                consecutiveFailures = 0;
                stats.reset();
                return true;
            }
            return false;
        }
    }

    public static String formatMs(double ms) {
        if (ms < 0) return "—";
        if (ms < 10) {
            // Satu desimal manual, tanpa String.format (hemat alokasi).
            long tenths = Math.round(ms * 10.0);
            return (tenths / 10) + "." + (tenths % 10);
        }
        return Long.toString(Math.round(ms));
    }

    /**
     * Format RAM proses (PSS, dalam KB dari Debug.MemoryInfo) menjadi MB
     * satu desimal gaya Indonesia, mis. "12,3 MB". Ini PSS proses Android,
     * bukan ukuran file APK.
     */
    public static String formatPssMb(int totalPssKb) {
        if (totalPssKb <= 0) return "— MB";
        long tenths = Math.round(totalPssKb * 10.0 / 1024.0);
        return (tenths / 10) + "," + (tenths % 10) + " MB";
    }

    /**
     * Validasi target: hanya IPv4 atau hostname yang sah.
     * Menolak spasi, karakter shell, dan target yang diawali '-' (anti
     * penyisipan opsi/command injection). Mengembalikan null bila sah,
     * atau pesan error Bahasa Indonesia bila tidak.
     */
    public static String validateTarget(String raw) {
        if (raw == null) return "Target kosong";
        String t = raw.trim();
        if (t.isEmpty()) return "Target kosong";
        if (t.length() > 253) return "Target terlalu panjang";
        if (t.startsWith("-")) return "Target tidak boleh diawali tanda minus";
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '-';
            if (!ok) {
                return "Target hanya boleh berisi huruf, angka, titik, dan minus";
            }
        }
        if (t.startsWith(".") || t.endsWith(".") || t.contains("..")) {
            return "Format target tidak valid";
        }
        // Bila semua label angka, harus IPv4 yang sah.
        String[] labels = t.split("\\.");
        boolean allNumeric = true;
        for (String label : labels) {
            if (!label.matches("[0-9]+")) {
                allNumeric = false;
                break;
            }
        }
        if (allNumeric) {
            if (labels.length != 4) return "Alamat IP harus 4 bagian, contoh 8.8.8.8";
            for (String label : labels) {
                if (label.length() > 3) return "Alamat IP tidak valid";
                int v;
                try {
                    v = Integer.parseInt(label);
                } catch (NumberFormatException e) {
                    return "Alamat IP tidak valid";
                }
                if (v < 0 || v > 255) return "Alamat IP tidak valid (0-255)";
            }
            return null;
        }
        // Hostname: tiap label 1-63 char, tidak diawali/diakhiri minus.
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63) {
                return "Format hostname tidak valid";
            }
            if (label.startsWith("-") || label.endsWith("-")) {
                return "Format hostname tidak valid";
            }
        }
        return null;
    }

    public static boolean isIpv4(String target) {
        return target != null && target.trim().matches("[0-9]+\\.[0-9]+\\.[0-9]+\\.[0-9]+");
    }

    /** Parse output ping. Mengembalikan ms, atau -1 bila tidak ada balasan. */
    public static double parsePingMs(String output) {
        if (output == null) return -1;
        Matcher m = TIME_PATTERN.matcher(output);
        if (!m.find()) return -1;
        try {
            double v = Double.parseDouble(m.group(2));
            if ("<".equals(m.group(1))) {
                // "time<1ms" artinya di bawah nilai itu; catat setengahnya.
                v = v / 2.0;
            }
            return v;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Klasifikasi kegagalan dari output ping menjadi pesan singkat. */
    public static String classifyPingError(String output) {
        if (output == null) return "gagal";
        String s = output.toLowerCase(Locale.US);
        if (s.contains("unknown host") || s.contains("name or service not known")
                || s.contains("cannot resolve") || s.contains("temporary failure in name resolution")
                || s.contains("no address associated")) {
            return "host tidak dikenal";
        }
        if (s.contains("network is unreachable") || s.contains("network unreachable")) {
            return "jaringan tidak terjangkau";
        }
        if (s.contains("destination host unreachable") || s.contains("destination unreachable")
                || s.contains("host unreachable")) {
            return "host tidak terjangkau";
        }
        if (s.contains("operation not permitted") || s.contains("permission denied")
                || s.contains("socket: operation")) {
            return "ICMP ditolak sistem";
        }
        if (s.contains("100% packet loss") || s.contains("0 received")
                || s.contains("request timeout") || s.contains("timed out")) {
            return "timeout";
        }
        return "timeout";
    }

    static boolean isSystemicIcmpFailure(String output) {
        if (output == null) return false;
        String s = output.toLowerCase(Locale.US);
        return s.contains("operation not permitted") || s.contains("permission denied")
                || s.contains("socket: operation") || s.contains("cannot create socket")
                || s.contains("socket: permission");
    }

    /**
     * Satu kali ping sesuai mode, untuk Tes Sekali. Mode Otomatis di sini
     * langsung mencoba TCP bila ICMP sekali itu gagal, supaya satu tes
     * tetap memberi jawaban saat VPN memblokir ICMP.
     */
    public static Result pingOnceMode(String target, int timeoutMs, String mode) {
        String m = normalizeMode(mode);
        if (MODE_TCP.equals(m)) return tcpPing(target, timeoutMs);
        Result icmp = icmpPing(target, timeoutMs);
        if (MODE_ICMP.equals(m) || icmp.success) return icmp;
        return tcpPing(target, timeoutMs);
    }

    /** Kompatibilitas lama: ICMP, fallback TCP bila sistem menolak ICMP. */
    public static Result pingOnce(String target, int timeoutMs) {
        Result icmp = icmpPing(target, timeoutMs);
        if (!icmp.success && ("ICMP ditolak sistem".equals(icmp.error)
                || "ICMP tidak tersedia".equals(icmp.error))) {
            return tcpPing(target, timeoutMs);
        }
        return icmp;
    }

    /**
     * Kumpulkan output proses di thread pemanggil (tanpa thread pembaca
     * tambahan): drain pipe sambil menunggu proses selesai, supaya pipe
     * tidak penuh/deadlock, dengan batas waktu tegas. Mengembalikan output,
     * atau null bila melewati batas waktu (proses sudah dihancurkan).
     */
    public static String collectOutput(Process process, long timeoutMs)
            throws IOException, InterruptedException {
        InputStream in = process.getInputStream();
        StringBuilder out = new StringBuilder(256);
        byte[] buffer = new byte[512];
        long deadline = System.currentTimeMillis() + Math.max(0, timeoutMs);
        while (true) {
            int available = in.available();
            if (available > 0) {
                int read = in.read(buffer, 0, Math.min(buffer.length, available));
                if (read > 0) {
                    out.append(new String(buffer, 0, read, "UTF-8"));
                    continue;
                }
            }
            if (!process.isAlive()) {
                // Proses selesai: drain sisa output sampai EOF.
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.append(new String(buffer, 0, read, "UTF-8"));
                }
                return out.toString();
            }
            if (System.currentTimeMillis() >= deadline) {
                process.destroy();
                // Reap sebentar supaya proses benar-benar mati.
                process.waitFor(500, TimeUnit.MILLISECONDS);
                return null;
            }
            Thread.sleep(20);
        }
    }

    /**
     * Satu kali ping ICMP asli, tanpa fallback apa pun.
     * timeoutMs adalah batas tunggu balasan.
     * Target diasumsikan sudah lolos validateTarget().
     */
    public static Result icmpPing(String target, int timeoutMs) {
        String t = target.trim();
        int waitSec = Math.max(1, (int) Math.ceil(timeoutMs / 1000.0));
        Process process = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "/system/bin/ping", "-c", "1", "-W", String.valueOf(waitSec), t);
            pb.redirectErrorStream(true);
            process = pb.start();
            // Baca output di thread ping ini juga (satu thread saja).
            String output = collectOutput(process, timeoutMs + 2000L);
            if (output == null) {
                return new Result(false, -1, METHOD_ICMP, "timeout");
            }
            double ms = parsePingMs(output);
            if (ms >= 0) {
                return new Result(true, ms, METHOD_ICMP, null);
            }
            if (isSystemicIcmpFailure(output)) {
                return new Result(false, -1, METHOD_ICMP, "ICMP ditolak sistem");
            }
            return new Result(false, -1, METHOD_ICMP, classifyPingError(output));
        } catch (IOException e) {
            // Binary ping tidak ada / tidak bisa dieksekusi.
            return new Result(false, -1, METHOD_ICMP, "ICMP tidak tersedia");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) process.destroy();
            return new Result(false, -1, METHOD_ICMP, "dibatalkan");
        }
    }

    /** Port TCP untuk fallback: 53 untuk DNS publik yang dikenal, selain itu 443. */
    public static int tcpPortFor(String target) {
        String t = target.trim();
        if ("8.8.8.8".equals(t) || "8.8.4.4".equals(t)
                || "1.1.1.1".equals(t) || "1.0.0.1".equals(t)
                || "9.9.9.9".equals(t) || "149.112.112.112".equals(t)) {
            return 53;
        }
        return 443;
    }

    /** Fallback: ukur waktu TCP connect. Ditandai jujur sebagai TCP. */
    public static Result tcpPing(String target, int timeoutMs) {
        String t = target.trim();
        int port = tcpPortFor(t);
        Socket socket = new Socket();
        try {
            InetAddress address = InetAddress.getByName(t);
            long start = System.nanoTime();
            socket.connect(new InetSocketAddress(address, port), timeoutMs);
            double ms = (System.nanoTime() - start) / 1000000.0;
            return new Result(true, ms, METHOD_TCP, null, port);
        } catch (UnknownHostException e) {
            return new Result(false, -1, METHOD_TCP, "host tidak dikenal", port);
        } catch (SocketTimeoutException e) {
            return new Result(false, -1, METHOD_TCP, "timeout", port);
        } catch (ConnectException e) {
            // Koneksi ditolak berarti host menjawab (RST) — host terjangkau,
            // hanya portnya tertutup. RTT tidak terukur bersih, jadi gagal.
            String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.US);
            if (msg.contains("refused")) {
                return new Result(false, -1, METHOD_TCP, "port TCP tertutup", port);
            }
            if (msg.contains("unreachable")) {
                return new Result(false, -1, METHOD_TCP, "jaringan tidak terjangkau", port);
            }
            return new Result(false, -1, METHOD_TCP, "gagal terhubung", port);
        } catch (IOException e) {
            return new Result(false, -1, METHOD_TCP, "gagal terhubung", port);
        } finally {
            try { socket.close(); } catch (IOException ignored) { }
        }
    }
}
