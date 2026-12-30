import com.fatkhur.bozz.PanelStyle;
import com.fatkhur.bozz.PingEngine;

/** Unit test JVM untuk panel mikro PingMeteor. Jalankan lewat run-tests.sh. */
public class PanelStyleTest {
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
        // --- Teks ringkas satu baris, tanpa kata metode ---
        check("null -> … tanpa ×", "…".equals(PanelStyle.compactText(null)));
        check("94ms ringkas tanpa ×", "94ms".equals(PanelStyle.compactText(
                new PingEngine.Result(true, 94, PingEngine.METHOD_ICMP, null))));
        check("3.8ms ringkas tanpa ×", "3.8ms".equals(PanelStyle.compactText(
                new PingEngine.Result(true, 3.8, PingEngine.METHOD_TCP, null, 53))));
        check("111ms ringkas tanpa ×", "111ms".equals(PanelStyle.compactText(
                new PingEngine.Result(true, 111.2, PingEngine.METHOD_ICMP, null))));
        check("tanpa kata ICMP", !PanelStyle.compactText(
                new PingEngine.Result(true, 94, PingEngine.METHOD_ICMP, null))
                .contains("ICMP"));
        check("tanpa kata TCP", !PanelStyle.compactText(
                new PingEngine.Result(true, 94, PingEngine.METHOD_TCP, null, 443))
                .contains("TCP"));
        check("timeout ringkas tanpa ×", "timeout".equals(PanelStyle.compactText(
                new PingEngine.Result(false, -1, PingEngine.METHOD_ICMP, "timeout"))));
        check("host tidak dikenal -> host? tanpa ×", "host?".equals(
                PanelStyle.compactText(new PingEngine.Result(
                        false, -1, PingEngine.METHOD_TCP, "host tidak dikenal", 443))));
        check("tidak terjangkau -> putus tanpa ×", "putus".equals(
                PanelStyle.compactText(new PingEngine.Result(
                        false, -1, PingEngine.METHOD_ICMP, "jaringan tidak terjangkau"))));
        check("error null -> gagal tanpa ×", "gagal".equals(PanelStyle.compactText(
                new PingEngine.Result(false, -1, PingEngine.METHOD_ICMP, null))));

        check("teks sukses tidak mengandung tanda ×",
                !PanelStyle.compactText(new PingEngine.Result(
                        true, 66, PingEngine.METHOD_ICMP, null)).contains("×"));
        check("teks gagal tidak mengandung tanda ×",
                !PanelStyle.compactText(new PingEngine.Result(
                        false, -1, PingEngine.METHOD_ICMP, "timeout"))
                        .contains("×"));
        check("error ICMP tanpa tanda ×",
                "ICMP!".equals(PanelStyle.shortError("ICMP tidak tersedia")));
        check("error port tanpa tanda ×",
                "port!".equals(PanelStyle.shortError("port TCP tertutup")));

        // --- Ukuran panel: Super Mikro paling kecil, nilai lama tetap ---
        check("default tetap Mikro untuk instalasi/pilihan lama",
                PanelStyle.DEFAULT_SIZE == PanelStyle.SIZE_MIKRO);
        check("nilai lama Mikro tetap 0", PanelStyle.SIZE_MIKRO == 0);
        check("nilai lama Kecil tetap 1", PanelStyle.SIZE_KECIL == 1);
        check("nilai lama Normal tetap 2", PanelStyle.SIZE_NORMAL == 2);
        check("Super Mikro nilai baru 3",
                PanelStyle.SIZE_SUPER_MIKRO == 3);
        check("normalize Super Mikro",
                PanelStyle.normalizeSize(3) == PanelStyle.SIZE_SUPER_MIKRO);
        check("normalize ukuran invalid -> Mikro",
                PanelStyle.normalizeSize(99) == PanelStyle.SIZE_MIKRO);
        check("normalize ukuran negatif -> Mikro",
                PanelStyle.normalizeSize(-1) == PanelStyle.SIZE_MIKRO);
        check("urutan UI Super Mikro/Mikro/Kecil/Normal",
                PanelStyle.sizeAtPosition(0) == PanelStyle.SIZE_SUPER_MIKRO
                        && PanelStyle.sizeAtPosition(1) == PanelStyle.SIZE_MIKRO
                        && PanelStyle.sizeAtPosition(2) == PanelStyle.SIZE_KECIL
                        && PanelStyle.sizeAtPosition(3) == PanelStyle.SIZE_NORMAL);
        check("migrasi posisi Mikro lama",
                PanelStyle.positionForSize(0) == 1);
        check("migrasi posisi Kecil lama",
                PanelStyle.positionForSize(1) == 2);
        check("migrasi posisi Normal lama",
                PanelStyle.positionForSize(2) == 3);
        check("posisi Super Mikro paling atas",
                PanelStyle.positionForSize(PanelStyle.SIZE_SUPER_MIKRO) == 0);
        check("posisi invalid -> Mikro",
                PanelStyle.sizeAtPosition(99) == PanelStyle.SIZE_MIKRO
                        && PanelStyle.positionForSize(99) == 1);
        check("label Super Mikro",
                "Super Mikro".equals(PanelStyle.sizeLabel(
                        PanelStyle.SIZE_SUPER_MIKRO)));
        check("label Mikro", "Mikro".equals(PanelStyle.sizeLabel(0)));
        check("label Kecil", "Kecil".equals(PanelStyle.sizeLabel(1)));
        check("label Normal", "Normal".equals(PanelStyle.sizeLabel(2)));
        check("huruf Super Mikro 9sp",
                PanelStyle.textSp(PanelStyle.SIZE_SUPER_MIKRO) == 9);
        check("huruf Mikro 11sp", PanelStyle.textSp(PanelStyle.SIZE_MIKRO) == 11);
        check("huruf naik per ukuran",
                PanelStyle.textSp(PanelStyle.SIZE_SUPER_MIKRO)
                        < PanelStyle.textSp(PanelStyle.SIZE_MIKRO)
                        && PanelStyle.textSp(PanelStyle.SIZE_MIKRO)
                        < PanelStyle.textSp(PanelStyle.SIZE_KECIL)
                        && PanelStyle.textSp(PanelStyle.SIZE_KECIL)
                        < PanelStyle.textSp(PanelStyle.SIZE_NORMAL));
        check("padding Super Mikro 4x1dp",
                PanelStyle.padHorizontalDp(PanelStyle.SIZE_SUPER_MIKRO) == 4
                        && PanelStyle.padVerticalDp(
                        PanelStyle.SIZE_SUPER_MIKRO) == 1);
        check("padding vertikal Mikro tipis 2dp",
                PanelStyle.padVerticalDp(PanelStyle.SIZE_MIKRO) == 2);
        check("padding naik per ukuran",
                PanelStyle.padHorizontalDp(PanelStyle.SIZE_SUPER_MIKRO)
                        < PanelStyle.padHorizontalDp(PanelStyle.SIZE_MIKRO)
                        && PanelStyle.padHorizontalDp(PanelStyle.SIZE_MIKRO)
                        < PanelStyle.padHorizontalDp(PanelStyle.SIZE_KECIL)
                        && PanelStyle.padHorizontalDp(PanelStyle.SIZE_KECIL)
                        < PanelStyle.padHorizontalDp(PanelStyle.SIZE_NORMAL));
        check("sudut Super Mikro lebih kecil",
                PanelStyle.cornerRadiusDp(PanelStyle.SIZE_SUPER_MIKRO)
                        < PanelStyle.cornerRadiusDp(PanelStyle.SIZE_MIKRO));
        check("Super Mikro globe+66ms tetap kira-kira 44x14dp tanpa ×",
                PanelStyle.estimatedPanelWidthDp(
                        PanelStyle.SIZE_SUPER_MIKRO, "66ms") == 44
                        && PanelStyle.estimatedPanelHeightDp(
                        PanelStyle.SIZE_SUPER_MIKRO) == 14);
        check("Super Mikro globe tidak membengkak dari 44dp titik lama",
                PanelStyle.estimatedPanelWidthDp(
                        PanelStyle.SIZE_SUPER_MIKRO, "66ms") <= 44);
        check("Mikro globe+66ms tetap kira-kira 58x18dp tanpa ×",
                PanelStyle.estimatedPanelWidthDp(
                        PanelStyle.SIZE_MIKRO, "66ms") == 58
                        && PanelStyle.estimatedPanelHeightDp(
                        PanelStyle.SIZE_MIKRO) == 18);
        check("detail Super Mikro tetap terbaca",
                PanelStyle.textSp(PanelStyle.SIZE_SUPER_MIKRO)
                        * PanelStyle.detailScale(PanelStyle.SIZE_SUPER_MIKRO)
                        >= 10f);
        check("detail Mikro tetap terbaca",
                PanelStyle.detailScale(PanelStyle.SIZE_MIKRO) >= 0.9f);

        // --- Globe berputar: ukuran, sudut, meridian, status warna ---
        check("globe Super Mikro 10dp",
                PanelStyle.globeDiameterDp(PanelStyle.SIZE_SUPER_MIKRO) == 10);
        check("globe Mikro 12dp",
                PanelStyle.globeDiameterDp(PanelStyle.SIZE_MIKRO) == 12);
        check("globe membesar per ukuran panel",
                PanelStyle.globeDiameterDp(PanelStyle.SIZE_SUPER_MIKRO)
                        < PanelStyle.globeDiameterDp(PanelStyle.SIZE_MIKRO)
                        && PanelStyle.globeDiameterDp(PanelStyle.SIZE_MIKRO)
                        < PanelStyle.globeDiameterDp(PanelStyle.SIZE_KECIL)
                        && PanelStyle.globeDiameterDp(PanelStyle.SIZE_KECIL)
                        < PanelStyle.globeDiameterDp(PanelStyle.SIZE_NORMAL));
        check("jarak globe Super Mikro 2dp",
                PanelStyle.globeGapDp(PanelStyle.SIZE_SUPER_MIKRO) == 2);
        check("frame globe hemat sekitar 15fps",
                PanelStyle.GLOBE_FRAME_MS >= 50
                        && PanelStyle.GLOBE_FRAME_MS <= 83);
        check("sudut maju 6 derajat per frame",
                PanelStyle.advanceAngle(0, 1) == 6
                        && PanelStyle.advanceAngle(10, 5) == 40);
        check("sudut berputar penuh kembali ke awal",
                PanelStyle.advanceAngle(0, 60) == 0);
        check("sudut melewati 360 dibungkus",
                PanelStyle.advanceAngle(358, 1) == 4);
        check("sudut negatif dinormalisasi",
                PanelStyle.normalizeAngle(-6) == 354);
        check("meridian lebar penuh pada 0 derajat",
                Math.abs(PanelStyle.meridianRadiusFactor(0, 0) - 1f) < 0.001f);
        check("meridian menyempit pada 90 derajat",
                PanelStyle.meridianRadiusFactor(90, 0) < 0.001f);
        check("meridian berubah saat globe berputar",
                PanelStyle.meridianRadiusFactor(0, 0)
                        != PanelStyle.meridianRadiusFactor(30, 0));
        check("status awal abu-abu (null)",
                PanelStyle.statusKind(null) == PanelStyle.STATUS_INITIAL);
        check("status hijau ping cepat",
                PanelStyle.statusKind(new PingEngine.Result(
                        true, 34, PingEngine.METHOD_ICMP, null))
                        == PanelStyle.STATUS_FAST);
        check("status kuning ping sedang",
                PanelStyle.statusKind(new PingEngine.Result(
                        true, 66, PingEngine.METHOD_ICMP, null))
                        == PanelStyle.STATUS_MEDIUM);
        check("status oranye ping lambat",
                PanelStyle.statusKind(new PingEngine.Result(
                        true, 150, PingEngine.METHOD_ICMP, null))
                        == PanelStyle.STATUS_SLOW);
        check("status merah timeout",
                PanelStyle.statusKind(new PingEngine.Result(
                        false, -1, PingEngine.METHOD_ICMP, "timeout"))
                        == PanelStyle.STATUS_FAILED);
        check("batas warna 50ms masuk kuning",
                PanelStyle.statusKind(new PingEngine.Result(
                        true, 50, PingEngine.METHOD_ICMP, null))
                        == PanelStyle.STATUS_MEDIUM);
        check("batas warna 120ms masuk oranye",
                PanelStyle.statusKind(new PingEngine.Result(
                        true, 120, PingEngine.METHOD_ICMP, null))
                        == PanelStyle.STATUS_SLOW);

        // --- Komet hijau mengelilingi empat sisi layar ---
        check("garis aktif secara bawaan",
                PanelStyle.DEFAULT_LINE_ENABLED);
        check("ketebalan garis bawaan paling kecil 2dp",
                PanelStyle.DEFAULT_LINE_THICKNESS_DP == 2);
        check("pilihan ketebalan garis 2/3/4dp",
                PanelStyle.LINE_THICKNESS_DP.length == 3
                        && PanelStyle.LINE_THICKNESS_DP[0] == 2
                        && PanelStyle.LINE_THICKNESS_DP[1] == 3
                        && PanelStyle.LINE_THICKNESS_DP[2] == 4);
        check("normalize ketebalan garis valid",
                PanelStyle.normalizeLineThicknessDp(2) == 2
                        && PanelStyle.normalizeLineThicknessDp(3) == 3
                        && PanelStyle.normalizeLineThicknessDp(4) == 4);
        check("normalize ketebalan garis invalid -> 2dp",
                PanelStyle.normalizeLineThicknessDp(1) == 2
                        && PanelStyle.normalizeLineThicknessDp(99) == 2);
        check("frame garis hemat sekitar 15fps",
                PanelStyle.LINE_FRAME_MS >= 50
                        && PanelStyle.LINE_FRAME_MS <= 83);
        check("garis tampil saat saklar aktif dan ping berhasil",
                PanelStyle.lineVisible(true, new PingEngine.Result(
                        true, 79, PingEngine.METHOD_ICMP, null)));
        check("garis tampil untuk ping TCP hasil fallback",
                PanelStyle.lineVisible(true, new PingEngine.Result(
                        true, 79, PingEngine.METHOD_TCP, null, 443)));
        check("garis hilang saat ping timeout",
                !PanelStyle.lineVisible(true, new PingEngine.Result(
                        false, -1, PingEngine.METHOD_ICMP, "timeout")));
        check("garis hilang sebelum hasil pertama",
                !PanelStyle.lineVisible(true, null));
        check("garis hilang bila saklar mati walau ping berhasil",
                !PanelStyle.lineVisible(false, new PingEngine.Result(
                        true, 34, PingEngine.METHOD_ICMP, null)));
        check("segmen mulai masuk dari tepi kiri",
                PanelStyle.lineSegmentStartFraction(0f) < 0f
                        && PanelStyle.lineSegmentEndFraction(0f) == 0f);
        check("segmen bergerak ke kanan saat fase maju",
                PanelStyle.lineSegmentStartFraction(0.25f)
                        > PanelStyle.lineSegmentStartFraction(0f)
                        && PanelStyle.lineSegmentStartFraction(0.5f)
                        > PanelStyle.lineSegmentStartFraction(0.25f)
                        && PanelStyle.lineSegmentStartFraction(0.75f)
                        > PanelStyle.lineSegmentStartFraction(0.5f));
        check("komet di tengah layar pada fase setengah",
                Math.abs(PanelStyle.lineCometTailFraction(0.5f)
                        - 0.33f) < 0.001f
                        && Math.abs(PanelStyle.lineCometHeadFraction(0.5f)
                        - 0.67f) < 0.001f);
        check("segmen keluar tepi kanan di akhir lintasan",
                PanelStyle.lineSegmentStartFraction(0.99f) > 0.9f);
        check("panjang komet proporsional 34% layar",
                Math.abs(PanelStyle.lineCometHeadFraction(0.4f)
                        - PanelStyle.lineCometTailFraction(0.4f)
                        - PanelStyle.LINE_COMET_FRACTION) < 0.001f
                        && PanelStyle.LINE_COMET_FRACTION == 0.34f);
        check("kepala komet selalu di kanan ekor",
                PanelStyle.lineCometHeadFraction(0.2f)
                        > PanelStyle.lineCometTailFraction(0.2f)
                        && PanelStyle.lineCometHeadFraction(0.8f)
                        > PanelStyle.lineCometTailFraction(0.8f));
        check("alias segmen lama sama dengan ekor-kepala komet",
                PanelStyle.lineSegmentStartFraction(0.4f)
                        == PanelStyle.lineCometTailFraction(0.4f)
                        && PanelStyle.lineSegmentEndFraction(0.4f)
                        == PanelStyle.lineCometHeadFraction(0.4f));
        check("rel komet hampir transparan penuh",
                PanelStyle.LINE_TRACK_ALPHA >= 0
                        && PanelStyle.LINE_TRACK_ALPHA <= 12);
        check("alpha ekor komet transparan dan kepala penuh",
                PanelStyle.lineCometAlphaAt(0f) == 0
                        && PanelStyle.lineCometAlphaAt(1f) == 255);
        check("alpha komet naik halus menuju kepala",
                PanelStyle.lineCometAlphaAt(0.2f)
                        < PanelStyle.lineCometAlphaAt(0.5f)
                        && PanelStyle.lineCometAlphaAt(0.5f)
                        < PanelStyle.lineCometAlphaAt(0.8f)
                        && PanelStyle.lineCometAlphaAt(0.8f)
                        < PanelStyle.lineCometAlphaAt(0.95f)
                        && PanelStyle.lineCometAlphaAt(0.95f) <= 255);
        check("alpha tengah ekor tetap rendah/transparan",
                PanelStyle.lineCometAlphaAt(0.45f) <= 32
                        && PanelStyle.lineCometAlphaAt(0.72f) <= 96);
        check("titik gradasi komet urut dari ekor ke kepala",
                PanelStyle.LINE_COMET_GRADIENT_POSITIONS.length
                        == PanelStyle.LINE_COMET_ALPHAS.length
                        && PanelStyle.LINE_COMET_GRADIENT_POSITIONS[0] == 0f
                        && PanelStyle.LINE_COMET_GRADIENT_POSITIONS[
                        PanelStyle.LINE_COMET_GRADIENT_POSITIONS.length - 1]
                        == 1f);
        check("alpha komet di luar rentang dibatasi aman",
                PanelStyle.lineCometAlphaAt(-1f) == 0
                        && PanelStyle.lineCometAlphaAt(2f) == 255);
        check("fase garis maju per frame",
                Math.abs(PanelStyle.advanceLinePhase(0f, 1)
                        - PanelStyle.LINE_PHASE_PER_FRAME) < 0.0001f
                        && PanelStyle.advanceLinePhase(0.5f, 10) > 0.5f);
        check("fase garis berputar kembali ke awal",
                PanelStyle.normalizeLinePhase(1f) == 0f
                        && PanelStyle.advanceLinePhase(0.998f, 1) < 0.02f);
        check("fase garis negatif dinormalisasi",
                PanelStyle.normalizeLinePhase(-0.25f) == 0.75f);
        check("satu putaran komet keliling tidak terlalu cepat",
                PanelStyle.LINE_PHASE_PER_FRAME >= 0.0035f
                        && PanelStyle.LINE_PHASE_PER_FRAME <= 0.005f);

        // Area 100x200, ketebalan 2: garis tengah 98x198, keliling 592.
        check("keliling empat sisi dihitung dari garis tengah",
                PanelStyle.linePerimeterLength(100f, 200f, 2f) == 592f
                        && PanelStyle.linePerimeterInnerWidth(100f, 2f) == 98f
                        && PanelStyle.linePerimeterInnerHeight(200f, 2f)
                        == 198f);
        float[] topStart = PanelStyle.linePerimeterPoint(
                0f, 100f, 200f, 2f);
        float[] topMiddle = PanelStyle.linePerimeterPoint(
                49f, 100f, 200f, 2f);
        float[] topEnd = PanelStyle.linePerimeterPoint(
                98f, 100f, 200f, 2f);
        check("sisi atas berjalan kiri ke kanan",
                topStart[0] == 1f && topStart[1] == 1f
                        && topMiddle[0] == 50f && topMiddle[1] == 1f
                        && topEnd[0] == 99f && topEnd[1] == 1f
                        && topMiddle[2] == PanelStyle.LINE_SIDE_TOP);
        float[] rightMiddle = PanelStyle.linePerimeterPoint(
                197f, 100f, 200f, 2f);
        float[] bottomStart = PanelStyle.linePerimeterPoint(
                296f, 100f, 200f, 2f);
        check("sisi kanan berjalan atas ke bawah",
                rightMiddle[0] == 99f && rightMiddle[1] == 100f
                        && rightMiddle[2] == PanelStyle.LINE_SIDE_RIGHT
                        && bottomStart[0] == 99f && bottomStart[1] == 199f);
        float[] bottomMiddle = PanelStyle.linePerimeterPoint(
                345f, 100f, 200f, 2f);
        float[] bottomEnd = PanelStyle.linePerimeterPoint(
                394f, 100f, 200f, 2f);
        check("sisi bawah berjalan kanan ke kiri",
                bottomMiddle[0] == 50f && bottomMiddle[1] == 199f
                        && bottomMiddle[2] == PanelStyle.LINE_SIDE_BOTTOM
                        && bottomEnd[0] == 1f && bottomEnd[1] == 199f);
        float[] leftMiddle = PanelStyle.linePerimeterPoint(
                493f, 100f, 200f, 2f);
        float[] leftNearTop = PanelStyle.linePerimeterPoint(
                591f, 100f, 200f, 2f);
        check("sisi kiri berjalan bawah ke atas",
                leftMiddle[0] == 1f && leftMiddle[1] == 100f
                        && leftMiddle[2] == PanelStyle.LINE_SIDE_LEFT
                        && leftNearTop[0] == 1f && leftNearTop[1] == 2f);
        check("jarak keliling dibungkus melewati sudut awal",
                PanelStyle.linePerimeterPoint(592f, 100f, 200f, 2f)[0] == 1f
                        && PanelStyle.linePerimeterPoint(
                        -1f, 100f, 200f, 2f)[1] == 2f);
        float cometLength = PanelStyle.lineCometLength(100f, 200f, 2f);
        check("panjang komet 34% sisi terpanjang",
                Math.abs(cometLength - 67.32f) < 0.01f);
        // Kepala 10px sesudah sudut kanan atas: ekor masih di sisi atas,
        // jadi ekor gradasi membelok mengikuti sudut.
        float[] cornerHead = PanelStyle.linePerimeterPoint(
                108f, 100f, 200f, 2f);
        float[] cornerTail = PanelStyle.linePerimeterPoint(
                108f - cometLength, 100f, 200f, 2f);
        check("ekor komet melewati sudut atas-kanan dengan halus",
                cornerHead[2] == PanelStyle.LINE_SIDE_RIGHT
                        && cornerHead[0] == 99f && cornerHead[1] == 11f
                        && cornerTail[2] == PanelStyle.LINE_SIDE_TOP
                        && cornerTail[1] == 1f && cornerTail[0] < 99f);
        check("kepala komet mengikuti fase keliling",
                PanelStyle.lineCometHeadDistance(
                        0.5f, 100f, 200f, 2f) == 296f
                        && PanelStyle.lineCometHeadDistance(
                        1f, 100f, 200f, 2f) == 0f);
        check("ketebalan mengubah inset keliling secara konsisten",
                PanelStyle.linePerimeterLength(100f, 200f, 4f) == 584f
                        && PanelStyle.linePerimeterPoint(
                        0f, 100f, 200f, 4f)[0] == 2f);

        // --- Jumlah meteor, saklar independen, dan kunci panel ---
        check("panel aktif dan tidak terkunci secara bawaan",
                PanelStyle.DEFAULT_PANEL_ENABLED
                        && !PanelStyle.DEFAULT_PANEL_LOCKED);
        check("jumlah meteor bawaan 1",
                PanelStyle.DEFAULT_METEOR_COUNT == 1);
        check("jumlah meteor dibatasi 1..20",
                PanelStyle.normalizeMeteorCount(0) == 1
                        && PanelStyle.normalizeMeteorCount(1) == 1
                        && PanelStyle.normalizeMeteorCount(20) == 20
                        && PanelStyle.normalizeMeteorCount(99) == 20);
        check("panel dan meteor bisa hidup sendiri-sendiri",
                PanelStyle.anyVisualEnabled(true, false)
                        && PanelStyle.anyVisualEnabled(false, true)
                        && PanelStyle.anyVisualEnabled(true, true)
                        && !PanelStyle.anyVisualEnabled(false, false));
        check("meteor mati tidak tampil walau ping berhasil",
                !PanelStyle.meteorVisible(false, new PingEngine.Result(
                        true, 34, PingEngine.METHOD_ICMP, null)));
        check("meteor hidup tampil saat ping berhasil",
                PanelStyle.meteorVisible(true, new PingEngine.Result(
                        true, 34, PingEngine.METHOD_ICMP, null)));
        check("kunci panel melarang geser",
                !PanelStyle.canDragPanel(true)
                        && PanelStyle.canDragPanel(false));
        boolean phasesEven = true;
        for (int count = 1; count <= 20; count++) {
            float previous = PanelStyle.meteorPhase(0.1f, 0, count);
            for (int i = 1; i < count; i++) {
                float current = PanelStyle.meteorPhase(0.1f, i, count);
                float gap = PanelStyle.normalizeLinePhase(current - previous);
                if (Math.abs(gap - 1f / count) > 0.0001f) phasesEven = false;
                previous = current;
            }
        }
        check("meteor 1..20 tersebar merata", phasesEven);
        check("jarak meteor 20 adalah seperduapuluh keliling",
                Math.abs(PanelStyle.meteorSpacing(100f, 200f, 2f, 20)
                        - 592f / 20f) < 0.001f);
        float oneMeteorLength = PanelStyle.lineCometLength(
                100f, 200f, 2f, 1);
        float fiveMeteorLength = PanelStyle.lineCometLength(
                100f, 200f, 2f, 5);
        float twentyMeteorLength = PanelStyle.lineCometLength(
                100f, 200f, 2f, 20);
        check("ekor satu meteor mempertahankan tampilan lama",
                Math.abs(oneMeteorLength - cometLength) < 0.001f);
        check("ekor menyesuaikan saat meteor banyak",
                twentyMeteorLength < fiveMeteorLength
                        && fiveMeteorLength <= oneMeteorLength);
        check("20 meteor tetap punya celah transparan",
                twentyMeteorLength
                        < PanelStyle.meteorSpacing(100f, 200f, 2f, 20)
                        && Math.abs(twentyMeteorLength
                        - PanelStyle.meteorSpacing(100f, 200f, 2f, 20)
                        * 0.72f) < 0.001f);
        check("segmen gambar dikurangi untuk meteor banyak",
                PanelStyle.meteorSegments(1) == 64
                        && PanelStyle.meteorSegments(20) == 18
                        && PanelStyle.meteorSegments(20) * 20 <= 360);

        // --- Warna meteor preset dan hue khusus ---
        check("warna meteor bawaan hijau preset 0 hue 145",
                PanelStyle.DEFAULT_METEOR_COLOR_PRESET == 0
                        && PanelStyle.DEFAULT_METEOR_COLOR_HUE == 145
                        && PanelStyle.meteorColorHue(0, 0) == 145);
        check("preset warna meteor lengkap",
                PanelStyle.METEOR_COLOR_PRESET_HUES.length == 8
                        && PanelStyle.meteorColorHue(1, 0) == 185
                        && PanelStyle.meteorColorHue(2, 0) == 215
                        && PanelStyle.meteorColorHue(3, 0) == 270
                        && PanelStyle.meteorColorHue(4, 0) == 330
                        && PanelStyle.meteorColorHue(5, 0) == 30
                        && PanelStyle.meteorColorHue(6, 0) == 48);
        check("preset putih saturasi nol",
                PanelStyle.meteorColorSaturation(7) == 0f);
        check("hue khusus dibungkus 0..359",
                PanelStyle.normalizeMeteorHue(-10) == 350
                        && PanelStyle.normalizeMeteorHue(370) == 10
                        && PanelStyle.meteorColorHue(
                        PanelStyle.METEOR_COLOR_CUSTOM, 370) == 10);
        check("preset warna invalid jatuh ke hijau",
                PanelStyle.normalizeMeteorColorPreset(99) == 0
                        && PanelStyle.meteorColorHue(99, 300) == 145);
        int greenTail = PanelStyle.meteorColorRgb(145, 1f, 0f);
        int greenHead = PanelStyle.meteorColorRgb(145, 1f, 1f);
        check("kepala hijau lebih terang dari ekor",
                ((greenHead >> 8) & 0xff) > ((greenTail >> 8) & 0xff)
                        && (greenHead & 0xff) > (greenTail & 0xff));
        int blueTail = PanelStyle.meteorColorRgb(215, 1f, 0f);
        check("ekor biru mengikuti hue pilihan",
                (blueTail & 0xff) > ((blueTail >> 16) & 0xff)
                        && (blueTail & 0xff) > ((blueTail >> 8) & 0xff));
        int whiteTail = PanelStyle.meteorColorRgb(0, 0f, 0f);
        int whiteHead = PanelStyle.meteorColorRgb(0, 0f, 1f);
        check("meteor putih netral dan kepala paling terang",
                ((whiteTail >> 16) & 0xff) == ((whiteTail >> 8) & 0xff)
                        && ((whiteTail >> 8) & 0xff) == (whiteTail & 0xff)
                        && whiteHead == 0xffffff);
        check("konversi HSV merah murni",
                PanelStyle.hsvToRgb(0, 1f, 1f) == 0xff0000);
        check("konversi HSV hue dibungkus",
                PanelStyle.hsvToRgb(360, 1f, 1f) == 0xff0000);

        // --- Transparansi ---
        check("default alpha 75%", PanelStyle.DEFAULT_ALPHA_PERCENT == 75);
        check("normalize alpha invalid -> 75",
                PanelStyle.normalizeAlphaPercent(10) == 75);
        check("alpha 55% -> 140", PanelStyle.alphaByte(55) == 140);
        check("alpha 75% -> 191", PanelStyle.alphaByte(75) == 191);
        check("alpha 90% -> 230", PanelStyle.alphaByte(90) == 230);
        check("alpha naik", PanelStyle.alphaByte(55) < PanelStyle.alphaByte(75)
                && PanelStyle.alphaByte(75) < PanelStyle.alphaByte(90));

        // --- Overlay meteor tidak memblokir sentuhan ---
        check("alpha jendela meteor <= batas untrusted touch 0,8",
                PanelStyle.OVERLAY_WINDOW_ALPHA <= PanelStyle.MAX_OBSCURING_OPACITY
                        && PanelStyle.OVERLAY_WINDOW_ALPHA == 0.8f);
        check("opacity gabungan dua jendela 0,8 terhitung benar",
                Math.abs(PanelStyle.combinedOpacity(0.8f, 0.8f) - 0.96f) < 0.001f
                        && PanelStyle.combinedOpacity(0f, 0.8f) == 0.8f);
        check("strip meteor tipis, tengah layar bebas overlay",
                PanelStyle.meteorStripDp(2) == 16
                        && PanelStyle.meteorStripDp(4) == 24
                        && PanelStyle.meteorStripDp(4) * 2 < 360);
        check("fase strip sinkron dari jam sistem",
                PanelStyle.linePhaseAtTime(0) == 0f
                        && PanelStyle.linePhaseAtTime(7857) > 0.49f
                        && PanelStyle.linePhaseAtTime(7857) < 0.51f
                        && PanelStyle.linePhaseAtTime(15714) < 0.01f);


        // --- Geometri strip: sudut tidak tumpang tindih, bawah tepat ---
        int[][] rects = PanelStyle.stripRects(1080, 2200, 87);
        boolean noOverlap = true;
        for (int a = 0; a < 4; a++) {
            for (int b = a + 1; b < 4; b++) {
                int[] r = rects[a];
                int[] q = rects[b];
                if (r[0] < q[0] + q[2] && q[0] < r[0] + r[2]
                        && r[1] < q[1] + q[3] && q[1] < r[1] + r[3]) {
                    noOverlap = false;
                }
            }
        }
        check("strip sudut tidak tumpang tindih (tidak double-draw)",
                noOverlap);
        check("strip atas/bawah memiliki sudut, kiri/kanan di antaranya",
                rects[0][0] == 0 && rects[0][1] == 0
                        && rects[0][2] == 1080 && rects[0][3] == 87
                        && rects[1][0] == 1080 - 87 && rects[1][1] == 87
                        && rects[1][3] == 2200 - 174
                        && rects[3][0] == 0 && rects[3][1] == 87
                        && rects[3][3] == 2200 - 174);
        check("dasar strip bawah tepat di dasar bingkai di atas nav bar",
                rects[2][1] + rects[2][3] == 2200 && rects[2][2] == 1080
                        && rects[1][1] + rects[1][3] == rects[2][1]
                        && rects[3][1] + rects[3][3] == rects[2][1]);
        check("tengah layar bebas strip overlay",
                rects[3][0] + rects[3][2] < 540
                        && rects[1][0] > 540
                        && rects[0][1] + rects[0][3] < 1100
                        && rects[2][1] > 1100);
        check("lebar strip cukup untuk kepala meteor tanpa clip persegi",
                PanelStyle.meteorStripDp(2) > 1.3f * 2
                        && PanelStyle.meteorStripDp(4) > 1.3f * 4);


        // Bingkai fisik mirip realme 5 Pro (1080x2340, status 80, nav 126):
        // strip atas tepat di bawah status bar, strip bawah tepat di atas
        // nav bar, bukan melintas di tengah-bawah layar (bug 2026-12-30
        // akibat heightPixels area pakai dikurangi bar dua kali).
        int[] frame = PanelStyle.frameRect(1080, 2340, 80, 126);
        check("bingkai mulai tepat di bawah status bar",
                frame[0] == 0 && frame[1] == 80 && frame[2] == 1080);
        check("bingkai berakhir tepat di atas nav bar",
                frame[1] + frame[3] == 2340 - 126);
        int[][] frameRects = PanelStyle.stripRects(frame[2], frame[3], 87);
        check("strip atas fisik tepat di bawah status bar",
                frame[1] + frameRects[0][1] == 80);
        check("strip bawah fisik tepat di atas tombol navigasi",
                frame[1] + frameRects[2][1] + frameRects[2][3] == 2340 - 126
                        && frame[1] + frameRects[2][1] > 2340 * 0.9);
        check("strip kiri/kanan di tepi fisik layar",
                frameRects[3][0] == 0
                        && frameRects[1][0] + frameRects[1][2] == 1080);
        int[] gestureFrame = PanelStyle.frameRect(1080, 2340, 80, 36);
        check("nav gesture kecil: bingkai tetap sampai atas gesture bar",
                gestureFrame[1] + gestureFrame[3] == 2340 - 36);
        int[] bareFrame = PanelStyle.frameRect(1080, 2340, 0, 0);
        check("tanpa bar sistem bingkai = layar penuh",
                bareFrame[1] == 0 && bareFrame[3] == 2340);


        System.out.println("PanelStyleTest: PASS " + passed + " FAIL " + failed);
        if (failed > 0) System.exit(1);
    }
}
