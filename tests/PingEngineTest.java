import com.fatkhur.bozz.PingEngine;

/** Unit test JVM sederhana untuk PingEngine. Jalankan lewat run-tests.sh. */
public class PingEngineTest {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("OK   " + name);
        } else {
            failed++;
            System.out.println("FAIL " + name);
        }
    }

    private static boolean close(double a, double b) {
        return Math.abs(a - b) < 0.001;
    }

    public static void main(String[] args) {
        // --- Parser output ping ---
        String ok = "PING 8.8.8.8 (8.8.8.8) 56(84) bytes of data.\n"
                + "64 bytes from 8.8.8.8: icmp_seq=1 ttl=117 time=23.4 ms\n"
                + "\n--- 8.8.8.8 ping statistics ---\n"
                + "1 packets transmitted, 1 received, 0% packet loss, time 0ms\n";
        check("parse sukses 23.4ms", close(PingEngine.parsePingMs(ok), 23.4));

        String fast = "64 bytes from 1.1.1.1: icmp_seq=1 ttl=64 time<1ms";
        check("parse time<1ms", close(PingEngine.parsePingMs(fast), 0.5));

        String intMs = "64 bytes from google.com: icmp_seq=1 ttl=55 time=12 ms";
        check("parse time=12 ms", close(PingEngine.parsePingMs(intMs), 12));

        String timeout = "PING 10.255.255.1 (10.255.255.1) 56(84) bytes of data.\n"
                + "\n--- 10.255.255.1 ping statistics ---\n"
                + "1 packets transmitted, 0 received, 100% packet loss, time 0ms\n";
        check("parse timeout = -1", PingEngine.parsePingMs(timeout) == -1);
        check("klasifikasi timeout",
                "timeout".equals(PingEngine.classifyPingError(timeout)));

        String unreachable = "From 192.168.1.1 icmp_seq=1 Destination Host Unreachable";
        check("parse unreachable = -1", PingEngine.parsePingMs(unreachable) == -1);
        check("klasifikasi unreachable",
                "host tidak terjangkau".equals(PingEngine.classifyPingError(unreachable)));

        String netUnreachable = "ping: connect: Network is unreachable";
        check("klasifikasi network unreachable",
                "jaringan tidak terjangkau".equals(
                        PingEngine.classifyPingError(netUnreachable)));

        String unknown = "ping: unknown host contoh.invalid";
        check("klasifikasi unknown host",
                "host tidak dikenal".equals(PingEngine.classifyPingError(unknown)));

        String denied = "ping: socket: Operation not permitted";
        check("klasifikasi ICMP ditolak",
                "ICMP ditolak sistem".equals(PingEngine.classifyPingError(denied)));

        check("parse null aman", PingEngine.parsePingMs(null) == -1);
        check("parse kosong aman", PingEngine.parsePingMs("") == -1);

        // --- Validasi target ---
        check("8.8.8.8 sah", PingEngine.validateTarget("8.8.8.8") == null);
        check("1.1.1.1 sah", PingEngine.validateTarget("1.1.1.1") == null);
        check("google.com sah", PingEngine.validateTarget("google.com") == null);
        check("sub.domain.co.id sah",
                PingEngine.validateTarget("sub.domain.co.id") == null);
        check("hostname minus sah",
                PingEngine.validateTarget("my-server.local") == null);
        check("spasi ditolak", PingEngine.validateTarget("8.8.8.8 1.1.1.1") != null);
        check("semicolon ditolak",
                PingEngine.validateTarget("8.8.8.8; rm -rf /") != null);
        check("pipe ditolak", PingEngine.validateTarget("a.com|cat") != null);
        check("dollar ditolak", PingEngine.validateTarget("$(reboot)") != null);
        check("opsi minus ditolak", PingEngine.validateTarget("-c") != null);
        check("opsi -W ditolak", PingEngine.validateTarget("-W 1 8.8.8.8") != null);
        check("IP >255 ditolak", PingEngine.validateTarget("999.1.1.1") != null);
        check("IP 3 bagian ditolak", PingEngine.validateTarget("8.8.8") != null);
        check("kosong ditolak", PingEngine.validateTarget("") != null);
        check("null ditolak", PingEngine.validateTarget(null) != null);
        check("titik ganda ditolak", PingEngine.validateTarget("a..b.com") != null);
        check("underscore ditolak", PingEngine.validateTarget("my_host.com") != null);
        check("slash ditolak", PingEngine.validateTarget("google.com/path") != null);

        // --- Port TCP fallback ---
        check("port DNS 8.8.8.8 = 53", PingEngine.tcpPortFor("8.8.8.8") == 53);
        check("port DNS 1.1.1.1 = 53", PingEngine.tcpPortFor("1.1.1.1") == 53);
        check("port hostname = 443", PingEngine.tcpPortFor("google.com") == 443);
        check("port IP lain = 443", PingEngine.tcpPortFor("203.0.113.5") == 443);

        // --- Statistik ---
        PingEngine.Stats stats = new PingEngine.Stats();
        check("stats kosong", stats.sent() == 0 && stats.lossPercent() == 0);
        stats.add(new PingEngine.Result(true, 10, "ICMP", null));
        stats.add(new PingEngine.Result(true, 20, "ICMP", null));
        stats.add(new PingEngine.Result(false, -1, "ICMP", "timeout"));
        stats.add(new PingEngine.Result(true, 60, "ICMP", null));
        check("stats sent=4", stats.sent() == 4);
        check("stats received=3", stats.received() == 3);
        check("stats avg=30", close(stats.avg(), 30));
        check("stats min=10", close(stats.min(), 10));
        check("stats max=60", close(stats.max(), 60));
        check("stats loss=25%", close(stats.lossPercent(), 25));
        check("stats summary berisi loss", stats.summary().contains("Loss 25%"));

        PingEngine.Stats allFail = new PingEngine.Stats();
        allFail.add(new PingEngine.Result(false, -1, "ICMP", "timeout"));
        allFail.add(new PingEngine.Result(false, -1, "ICMP", "timeout"));
        check("stats semua gagal loss 100%", close(allFail.lossPercent(), 100));
        check("stats semua gagal avg -1", allFail.avg() == -1);

        stats.reset();
        check("stats reset", stats.sent() == 0 && stats.received() == 0);

        // --- Format ---
        check("format 23.4", "23".equals(PingEngine.formatMs(23.4)));
        check("format 5.25", "5.3".equals(PingEngine.formatMs(5.25)));
        check("format negatif", "—".equals(PingEngine.formatMs(-1)));

        // --- Mode & sesi otomatis anti-timeout VPN ---
        check("mode tidak dikenal -> otomatis",
                PingEngine.MODE_AUTO.equals(PingEngine.normalizeMode("aneh")));
        check("mode null -> otomatis",
                PingEngine.MODE_AUTO.equals(PingEngine.normalizeMode(null)));
        check("label mode otomatis",
                PingEngine.modeLabel(PingEngine.MODE_AUTO).contains("anti-timeout VPN"));
        check("port 8.8.4.4 = 53", PingEngine.tcpPortFor("8.8.4.4") == 53);
        check("label TCP:53", "TCP:53".equals(
                new PingEngine.Result(true, 30, "TCP", null, 53).methodLabel()));
        check("label ICMP polos", "ICMP".equals(
                new PingEngine.Result(true, 30, "ICMP", null).methodLabel()));

        PingEngine.Result icmpFail =
                new PingEngine.Result(false, -1, "ICMP", "timeout");
        PingEngine.Result icmpOk =
                new PingEngine.Result(true, 25, "ICMP", null);
        PingEngine.Result tcpOk =
                new PingEngine.Result(true, 80, "TCP", null, 53);

        // Otomatis: 2 gagal belum pindah, sukses mereset hitungan.
        PingEngine.Session auto = new PingEngine.Session(PingEngine.MODE_AUTO);
        check("otomatis mulai ICMP", "ICMP".equals(auto.currentMethod()));
        check("gagal ke-1 belum pindah", !auto.record(icmpFail));
        check("gagal ke-2 belum pindah", !auto.record(icmpFail));
        auto.record(icmpOk);
        check("sukses mereset hitungan gagal",
                !auto.record(icmpFail) && !auto.record(icmpFail)
                        && "ICMP".equals(auto.currentMethod()));
        check("statistik ICMP sebelum pindah terisi",
                auto.stats().sent() == 5 && auto.stats().received() == 1);
        // Gagal ke-3 beruntun: pindah TCP + statistik direset.
        check("gagal ke-3 beruntun pindah TCP", auto.record(icmpFail));
        check("metode kini TCP", "TCP".equals(auto.currentMethod()));
        check("switchedToTcp tercatat", auto.switchedToTcp());
        check("statistik direset saat pindah",
                auto.stats().sent() == 0 && auto.stats().received() == 0);
        auto.record(tcpOk);
        auto.record(new PingEngine.Result(true, 100, "TCP", null, 53));
        check("statistik TCP bersih tidak tercampur ICMP",
                auto.stats().sent() == 2 && close(auto.stats().avg(), 90)
                        && close(auto.stats().lossPercent(), 0));
        // Menetap di TCP selama sesi (anti-flapping), walau ada hasil lain.
        check("tetap TCP selama sesi",
                !auto.record(tcpOk) && "TCP".equals(auto.currentMethod()));

        // ICMP ditolak sistem: langsung pindah tanpa menunggu 3 kali.
        PingEngine.Session deniedSession =
                new PingEngine.Session(PingEngine.MODE_AUTO);
        check("ICMP ditolak langsung pindah TCP", deniedSession.record(
                new PingEngine.Result(false, -1, "ICMP", "ICMP ditolak sistem")));
        PingEngine.Session missingSession =
                new PingEngine.Session(PingEngine.MODE_AUTO);
        check("ICMP tidak tersedia langsung pindah TCP", missingSession.record(
                new PingEngine.Result(false, -1, "ICMP", "ICMP tidak tersedia")));

        // Manual ICMP saja: tidak pernah pindah walau gagal terus.
        PingEngine.Session icmpOnly = new PingEngine.Session(PingEngine.MODE_ICMP);
        boolean icmpSwitched = false;
        for (int i = 0; i < 5; i++) icmpSwitched |= icmpOnly.record(icmpFail);
        check("ICMP saja tidak pindah",
                !icmpSwitched && "ICMP".equals(icmpOnly.currentMethod())
                        && icmpOnly.stats().sent() == 5);

        // Manual TCP saja: mulai langsung TCP.
        PingEngine.Session tcpOnly = new PingEngine.Session(PingEngine.MODE_TCP);
        check("TCP saja mulai TCP", "TCP".equals(tcpOnly.currentMethod()));
        tcpOnly.record(tcpOk);
        check("TCP saja statistik jalan", tcpOnly.stats().received() == 1);


        // --- Format RAM PSS & ms manual (v1.5 super ringan) ---
        check("PSS 12288 KB = 12,0 MB",
                "12,0 MB".equals(PingEngine.formatPssMb(12288)));
        check("PSS 15360 KB = 15,0 MB",
                "15,0 MB".equals(PingEngine.formatPssMb(15360)));
        check("PSS 1024 KB = 1,0 MB",
                "1,0 MB".equals(PingEngine.formatPssMb(1024)));
        check("PSS 0 aman", "— MB".equals(PingEngine.formatPssMb(0)));
        check("PSS negatif aman", "— MB".equals(PingEngine.formatPssMb(-5)));
        check("format 0.5", "0.5".equals(PingEngine.formatMs(0.5)));
        check("format 9.94", "9.9".equals(PingEngine.formatMs(9.94)));
        PingEngine.Stats stats2 = new PingEngine.Stats();
        stats2.add(new PingEngine.Result(true, 10, "ICMP", null));
        stats2.add(new PingEngine.Result(true, 20, "ICMP", null));
        stats2.add(new PingEngine.Result(false, -1, "ICMP", "timeout"));
        stats2.add(new PingEngine.Result(true, 60, "ICMP", null));
        check("summary manual tetap sama",
                stats2.summary().contains("Rata-rata 30 ms")
                        && stats2.summary().contains("Loss 25% (1/4)"));

        // --- collectOutput satu thread: output, output besar, timeout ---
        try {
            Process echo = new ProcessBuilder("/bin/sh", "-c",
                    "echo halo; echo dunia").redirectErrorStream(true).start();
            String echoOut = PingEngine.collectOutput(echo, 5000);
            check("collectOutput membaca output",
                    echoOut != null && echoOut.contains("halo")
                            && echoOut.contains("dunia"));

            Process big = new ProcessBuilder("/bin/sh", "-c",
                    "i=0; while [ $i -lt 8000 ]; do echo 0123456789; "
                    + "i=$((i+1)); done").redirectErrorStream(true).start();
            String bigOut = PingEngine.collectOutput(big, 10000);
            check("collectOutput besar tanpa deadlock",
                    bigOut != null && bigOut.length() > 80000);

            Process slow = new ProcessBuilder("/bin/sh", "-c", "sleep 5")
                    .redirectErrorStream(true).start();
            long t0 = System.currentTimeMillis();
            String slowOut = PingEngine.collectOutput(slow, 300);
            long elapsed = System.currentTimeMillis() - t0;
            check("collectOutput timeout mengembalikan null",
                    slowOut == null && elapsed < 3000);
            check("collectOutput timeout menghancurkan proses",
                    !slow.isAlive());
        } catch (Exception ex) {
            check("collectOutput tidak melempar exception: " + ex, false);
        }

        System.out.println();
        System.out.println("Hasil: " + passed + " lolos, " + failed + " gagal");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
