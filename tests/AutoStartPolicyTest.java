import com.fatkhur.bozz.AutoStartPolicy;

/** Unit test JVM untuk keputusan auto-start Ping. */
public class AutoStartPolicyTest {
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

    public static void main(String[] args) {
        String boot = "android.intent.action.BOOT_COMPLETED";
        String replaced = "android.intent.action.MY_PACKAGE_REPLACED";
        String quickboot = AutoStartPolicy.ACTION_QUICKBOOT_POWERON;

        check("boot + otomatis + izin = mulai",
                AutoStartPolicy.decideForEvent(boot, true, true)
                        == AutoStartPolicy.Decision.START);
        check("update + otomatis + izin = mulai",
                AutoStartPolicy.decideForEvent(replaced, true, true)
                        == AutoStartPolicy.Decision.START);
        check("quickboot + otomatis + izin = mulai",
                AutoStartPolicy.decideForEvent(quickboot, true, true)
                        == AutoStartPolicy.Decision.START);
        check("boot tanpa izin overlay = notifikasi izin",
                AutoStartPolicy.decideForEvent(boot, true, false)
                        == AutoStartPolicy.Decision.NOTIFY_PERMISSION);
        check("saklar mati tidak mulai walau izin ada",
                AutoStartPolicy.decideForEvent(boot, false, true)
                        == AutoStartPolicy.Decision.DO_NOTHING);
        check("saklar mati tidak mengganggu notifikasi",
                AutoStartPolicy.decideForEvent(replaced, false, false)
                        == AutoStartPolicy.Decision.DO_NOTHING);
        check("event lain diabaikan",
                AutoStartPolicy.decideForEvent(
                        "android.intent.action.TIME_SET", true, true)
                        == AutoStartPolicy.Decision.DO_NOTHING);
        check("action null aman",
                AutoStartPolicy.decideForEvent(null, true, true)
                        == AutoStartPolicy.Decision.DO_NOTHING);
        check("buka aplikasi + otomatis + izin = mulai",
                AutoStartPolicy.shouldStartOnOpen(true, true, false));
        check("buka aplikasi tanpa izin tidak mulai",
                !AutoStartPolicy.shouldStartOnOpen(true, false, false));
        check("saklar mati saat buka aplikasi tidak mulai",
                !AutoStartPolicy.shouldStartOnOpen(false, true, false));
        check("tidak mulai berulang dalam sesi UI yang sama",
                !AutoStartPolicy.shouldStartOnOpen(true, true, true));

        System.out.println();
        System.out.println("AutoStartPolicy: " + passed + " lolos, "
                + failed + " gagal");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
