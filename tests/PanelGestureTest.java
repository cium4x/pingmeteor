import com.fatkhur.bozz.PanelGesture;

/** Unit test JVM untuk tap/drag/tekan lama panel PingMeteor. */
public class PanelGestureTest {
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
        check("ketuk singkat adalah tap",
                PanelGesture.isTap(120, false, false));
        check("tekan 400ms bukan tap",
                !PanelGesture.isTap(400, false, false));
        check("drag bukan tap",
                !PanelGesture.isTap(120, true, false));
        check("tekan lama yang sudah berhenti bukan tap",
                !PanelGesture.isTap(120, false, true));

        check("gerakan 5dp belum drag",
                !PanelGesture.isDrag(5f, 0f));
        check("gerakan lebih dari 5dp adalah drag",
                PanelGesture.isDrag(5.1f, 0f)
                        && PanelGesture.isDrag(0f, -6f));
        check("gerakan kecil 3dp belum membatalkan tekan lama",
                !PanelGesture.cancelsLongPress(3f, -3f));
        check("gerakan awal lebih dari 3dp membatalkan tekan lama",
                PanelGesture.cancelsLongPress(3.1f, 0f)
                        && PanelGesture.cancelsLongPress(0f, -4f));

        check("tekan lama diam 800ms berhenti",
                PanelGesture.shouldFireLongPress(800, false, 0f, 0f));
        check("tekan belum 800ms tidak berhenti",
                !PanelGesture.shouldFireLongPress(799, false, 0f, 0f));
        check("mulai menggeser perlahan tidak berhenti",
                !PanelGesture.shouldFireLongPress(900, false, 4f, 0f));
        check("drag tidak berhenti walau lama",
                !PanelGesture.shouldFireLongPress(1200, true, 20f, 0f));
        check("jari diam dengan goyangan kecil tetap bisa berhenti",
                PanelGesture.shouldFireLongPress(900, false, 2f, -2f));

        System.out.println("PanelGestureTest: PASS " + passed
                + " FAIL " + failed);
        if (failed > 0) System.exit(1);
    }
}
