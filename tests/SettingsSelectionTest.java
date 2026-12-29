import com.fatkhur.bozz.PanelStyle;
import com.fatkhur.bozz.PingEngine;
import com.fatkhur.bozz.SettingsSelection;

public class SettingsSelectionTest {
    private static int passed = 0;
    private static int failed = 0;

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("FAIL: " + name);
        }
    }

    public static void main(String[] args) {
        check("preset 8.8.8.8", SettingsSelection.presetIndex("8.8.8.8") == 0);
        check("preset 1.1.1.1", SettingsSelection.presetIndex(" 1.1.1.1 ") == 1);
        check("preset google", SettingsSelection.presetIndex("Google.com") == 2);
        check("preset manual", SettingsSelection.presetIndex("example.com") == -1);
        check("preset null", SettingsSelection.presetIndex(null) == -1);

        check("interval 1", SettingsSelection.intervalIndex(1000) == 0);
        check("interval 2", SettingsSelection.intervalIndex(2000) == 1);
        check("interval 5", SettingsSelection.intervalIndex(5000) == 2);
        check("interval unknown", SettingsSelection.intervalIndex(3000) == 1);
        check("intervalAt valid", SettingsSelection.intervalAt(2) == 5000);
        check("intervalAt invalid", SettingsSelection.intervalAt(9) == 2000);
        check("intervalLabel", "2 detik".equals(
                SettingsSelection.intervalLabel(2000)));

        check("mode auto", SettingsSelection.modeIndex(PingEngine.MODE_AUTO) == 0);
        check("mode icmp", SettingsSelection.modeIndex(PingEngine.MODE_ICMP) == 1);
        check("mode tcp", SettingsSelection.modeIndex(PingEngine.MODE_TCP) == 2);
        check("mode unknown", SettingsSelection.modeIndex("xyz") == 0);
        check("modeAt valid", PingEngine.MODE_TCP.equals(
                SettingsSelection.modeAt(2)));
        check("modeAt invalid", PingEngine.MODE_AUTO.equals(
                SettingsSelection.modeAt(-1)));

        check("alpha 55", SettingsSelection.alphaIndex(55) == 0);
        check("alpha 75", SettingsSelection.alphaIndex(75) == 1);
        check("alpha 90", SettingsSelection.alphaIndex(90) == 2);
        check("alpha unknown", SettingsSelection.alphaIndex(60) == 1);
        check("alphaAt valid", SettingsSelection.alphaAt(0) == 55);
        check("alphaAt invalid", SettingsSelection.alphaAt(7) == 75);

        check("line thickness 2", SettingsSelection.lineThicknessIndex(2) == 0);
        check("line thickness 3", SettingsSelection.lineThicknessIndex(3) == 1);
        check("line thickness 4", SettingsSelection.lineThicknessIndex(4) == 2);
        check("line thickness unknown -> 2dp",
                SettingsSelection.lineThicknessIndex(99) == 0);
        check("lineThicknessAt valid",
                SettingsSelection.lineThicknessAt(0) == 2
                        && SettingsSelection.lineThicknessAt(2) == 4);
        check("lineThicknessAt invalid -> 2dp",
                SettingsSelection.lineThicknessAt(7) == 2
                        && SettingsSelection.lineThicknessAt(-1) == 2);
        check("line thickness label", "2 dp".equals(
                SettingsSelection.lineThicknessLabel(2)));
        check("line thickness label invalid", "2 dp".equals(
                SettingsSelection.lineThicknessLabel(99)));

        check("meteor slider 0 -> 1",
                SettingsSelection.meteorCountAtProgress(0) == 1);
        check("meteor slider 19 -> 20",
                SettingsSelection.meteorCountAtProgress(19) == 20);
        check("meteor slider dibatasi",
                SettingsSelection.meteorCountAtProgress(-5) == 1
                        && SettingsSelection.meteorCountAtProgress(99) == 20);
        check("progress meteor 1 dan 20",
                SettingsSelection.meteorProgressForCount(1) == 0
                        && SettingsSelection.meteorProgressForCount(20) == 19);
        check("stepper meteor naik turun",
                SettingsSelection.stepMeteorCount(1, 1) == 2
                        && SettingsSelection.stepMeteorCount(20, -1) == 19);
        check("stepper meteor berhenti di batas",
                SettingsSelection.stepMeteorCount(1, -1) == 1
                        && SettingsSelection.stepMeteorCount(20, 1) == 20);
        check("label jumlah meteor",
                "1 meteor".equals(SettingsSelection.meteorCountLabel(1))
                        && "20 meteor".equals(
                        SettingsSelection.meteorCountLabel(99)));

        check("label warna meteor lengkap",
                SettingsSelection.METEOR_COLOR_LABELS.length == 8
                        && "Hijau".equals(
                        SettingsSelection.meteorColorLabel(0))
                        && "Toska".equals(
                        SettingsSelection.meteorColorLabel(1))
                        && "Putih".equals(
                        SettingsSelection.meteorColorLabel(7)));
        check("label warna khusus",
                "Khusus".equals(SettingsSelection.meteorColorLabel(
                        PanelStyle.METEOR_COLOR_CUSTOM)));
        check("label hue khusus dibungkus",
                "Warna khusus: 10°".equals(
                        SettingsSelection.meteorHueLabel(370)));

        check("size super label", "Super Mikro".equals(
                SettingsSelection.sizeChipLabel(PanelStyle.SIZE_SUPER_MIKRO)));
        check("size mikro label", "Mikro".equals(
                SettingsSelection.sizeChipLabel(PanelStyle.SIZE_MIKRO)));
        check("size unknown label", "Mikro".equals(
                SettingsSelection.sizeChipLabel(99)));

        System.out.println("SettingsSelectionTest: PASS " + passed
                + " FAIL " + failed);
        if (failed > 0) System.exit(1);
    }
}
