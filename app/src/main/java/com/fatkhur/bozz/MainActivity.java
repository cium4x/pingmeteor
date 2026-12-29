package com.fatkhur.bozz;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Debug;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * Halaman utama PingMeteor: header ringkas dengan tombol utama di atas, lalu
 * kartu-kartu pengaturan (Status, Target, Pengukuran, Tampilan Panel,
 * Otomatis &amp; Baterai) dan Bantuan yang bisa dibuka/tutup. Penjelasan
 * panjang tidak lagi memenuhi halaman utama.
 */
public class MainActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 42;

    // Palet emerald/gold/teal, disesuaikan terang/gelap di onCreate.
    private int colorBg;
    private int colorCard;
    private int colorText;
    private int colorMuted;
    private int colorEmerald;
    private int colorTeal;
    private int colorGold;
    private int colorChipBg;
    private int colorBorder;
    private int colorHeaderText;
    private int colorHeaderMuted;

    private EditText targetInput;
    private TextView panelStatusView;
    private TextView resultView;
    private TextView statsView;
    private TextView overlayValueView;
    private TextView notifValueView;
    private TextView autoValueView;
    private TextView batteryValueView;
    private TextView ramValueView;
    private Button startButton;
    private Switch autoSwitch;
    private Switch panelSwitch;
    private Switch panelLockSwitch;
    private Switch lineSwitch;
    private TextView meteorCountValueView;
    private SeekBar meteorCountSeekBar;
    private TextView meteorHueValueView;
    private SeekBar meteorHueSeekBar;
    private TextView helpToggleView;
    private TextView helpBodyView;
    private boolean helpOpen = false;

    private String selectedMode = PingEngine.MODE_AUTO;
    private int selectedInterval = OverlayService.DEFAULT_INTERVAL_MS;
    private int selectedSize = PanelStyle.DEFAULT_SIZE;
    private int selectedAlpha = PanelStyle.DEFAULT_ALPHA_PERCENT;
    private boolean selectedPanelEnabled = PanelStyle.DEFAULT_PANEL_ENABLED;
    private boolean selectedPanelLocked = PanelStyle.DEFAULT_PANEL_LOCKED;
    private boolean selectedLineEnabled = PanelStyle.DEFAULT_LINE_ENABLED;
    private int selectedLineThickness = PanelStyle.DEFAULT_LINE_THICKNESS_DP;
    private int selectedMeteorCount = PanelStyle.DEFAULT_METEOR_COUNT;
    private int selectedMeteorColorPreset =
            PanelStyle.DEFAULT_METEOR_COLOR_PRESET;
    private int selectedMeteorColorHue =
            PanelStyle.DEFAULT_METEOR_COLOR_HUE;

    private final List<Button> targetChips = new ArrayList<Button>();
    private final List<Button> modeChips = new ArrayList<Button>();
    private final List<Button> intervalChips = new ArrayList<Button>();
    private final List<Button> sizeChips = new ArrayList<Button>();
    private final List<Button> alphaChips = new ArrayList<Button>();
    private final List<Button> lineThicknessChips = new ArrayList<Button>();
    private final List<Button> meteorColorChips = new ArrayList<Button>();

    private final CompoundButton.OnCheckedChangeListener autoSwitchListener =
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView,
                                             boolean isChecked) {
                    PingControl.setAutoEnabled(MainActivity.this, isChecked);
                    if (isChecked) {
                        toast("Otomatis aktif: PingMeteor menyala setelah HP booting/update");
                        autoStartAttempted = false;
                        maybeAutoStart();
                    } else {
                        toast("Otomatis mati: boot/update tidak menyalakan PingMeteor");
                    }
                    refreshStatus();
                }
            };

    private final CompoundButton.OnCheckedChangeListener panelSwitchListener =
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView,
                                             boolean isChecked) {
                    selectedPanelEnabled = isChecked;
                    applySelectedStyleLive();
                    if (isChecked) maybeAutoStart();
                    refreshStatus();
                }
            };

    private final CompoundButton.OnCheckedChangeListener panelLockListener =
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView,
                                             boolean isChecked) {
                    selectedPanelLocked = isChecked;
                    applySelectedStyleLive();
                    toast(isChecked
                            ? "Posisi panel terkunci"
                            : "Kunci posisi dibuka: panel bisa digeser");
                }
            };

    private final CompoundButton.OnCheckedChangeListener lineSwitchListener =
            new CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView,
                                             boolean isChecked) {
                    selectedLineEnabled = isChecked;
                    applySelectedStyleLive();
                    if (isChecked) maybeAutoStart();
                    refreshStatus();
                }
            };

    private boolean autoStartAttempted = false;
    private boolean openedForOverlayPermission = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PingEngine.Stats testStats = new PingEngine.Stats();
    private String testLast = "Belum dites";
    private String testMethod = "";
    private boolean testBusy = false;

    // Cache teks status: setText hanya bila berubah (hemat redraw/alokasi).
    private String lastPanelStatusText = "";
    private String lastResultText = "";
    private String lastStatsText = "";
    private String lastRamText = "";
    private final Debug.MemoryInfo memoryInfo = new Debug.MemoryInfo();
    private long lastRamUpdate = 0;

    private final Runnable refresher = new Runnable() {
        @Override
        public void run() {
            refreshStatus();
            // Polling hemat: 2 detik, dan hanya saat halaman terlihat
            // (dihentikan di onPause).
            handler.postDelayed(this, 2000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        initPalette();

        SharedPreferences prefs = getSharedPreferences(OverlayService.PREFS, MODE_PRIVATE);
        String savedTarget = prefs.getString(OverlayService.KEY_TARGET, "8.8.8.8");
        selectedInterval = SettingsSelection.intervalAt(SettingsSelection
                .intervalIndex(prefs.getInt(OverlayService.KEY_INTERVAL,
                        OverlayService.DEFAULT_INTERVAL_MS)));
        selectedMode = PingEngine.normalizeMode(
                prefs.getString(OverlayService.KEY_MODE, PingEngine.MODE_AUTO));
        selectedSize = PanelStyle.normalizeSize(
                prefs.getInt(OverlayService.KEY_SIZE, PanelStyle.DEFAULT_SIZE));
        selectedAlpha = PanelStyle.normalizeAlphaPercent(
                prefs.getInt(OverlayService.KEY_ALPHA,
                        PanelStyle.DEFAULT_ALPHA_PERCENT));
        // Pengguna lama belum punya kunci baru: panel aktif dan tidak
        // terkunci, meteor aktif 1 hijau, ketebalan paling kecil 2dp.
        selectedPanelEnabled = prefs.getBoolean(
                OverlayService.KEY_PANEL_ENABLED,
                PanelStyle.DEFAULT_PANEL_ENABLED);
        selectedPanelLocked = prefs.getBoolean(
                OverlayService.KEY_PANEL_LOCKED,
                PanelStyle.DEFAULT_PANEL_LOCKED);
        selectedLineEnabled = prefs.getBoolean(
                OverlayService.KEY_LINE_ENABLED,
                PanelStyle.DEFAULT_LINE_ENABLED);
        selectedLineThickness = PanelStyle.normalizeLineThicknessDp(
                prefs.getInt(OverlayService.KEY_LINE_THICKNESS_DP,
                        PanelStyle.DEFAULT_LINE_THICKNESS_DP));
        selectedMeteorCount = PanelStyle.normalizeMeteorCount(
                prefs.getInt(OverlayService.KEY_METEOR_COUNT,
                        PanelStyle.DEFAULT_METEOR_COUNT));
        selectedMeteorColorPreset = PanelStyle.normalizeMeteorColorPreset(
                prefs.getInt(OverlayService.KEY_METEOR_COLOR_PRESET,
                        PanelStyle.DEFAULT_METEOR_COLOR_PRESET));
        selectedMeteorColorHue = PanelStyle.normalizeMeteorHue(
                prefs.getInt(OverlayService.KEY_METEOR_COLOR_HUE,
                        PanelStyle.DEFAULT_METEOR_COLOR_HUE));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(colorBg);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(20), dp(16), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT,
                ScrollView.LayoutParams.WRAP_CONTENT));

        root.addView(buildHeaderCard());
        root.addView(buildStatusCard());
        root.addView(buildTargetCard(savedTarget));
        root.addView(buildMeasureCard());
        root.addView(buildPanelCard());
        root.addView(buildAutoCard());
        root.addView(buildHelpCard());

        refreshAllChips();
        setContentView(scroll);
        openedForOverlayPermission = getIntent() != null
                && getIntent().getBooleanExtra(
                PingControl.EXTRA_OPEN_OVERLAY_SETTINGS, false);
        refreshStatus();
        if (openedForOverlayPermission && !Settings.canDrawOverlays(this)) {
            openOverlaySettings();
        } else {
            maybeAutoStart();
        }
    }

    private void initPalette() {
        boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        if (night) {
            colorBg = Color.rgb(12, 26, 22);
            colorCard = Color.rgb(20, 38, 31);
            colorText = Color.rgb(234, 245, 240);
            colorMuted = Color.rgb(168, 194, 184);
            colorEmerald = Color.rgb(14, 124, 102);
            colorTeal = Color.rgb(47, 191, 155);
            colorGold = Color.rgb(227, 185, 62);
            colorChipBg = Color.rgb(29, 53, 44);
            colorBorder = Color.rgb(39, 71, 59);
        } else {
            colorBg = Color.rgb(242, 247, 244);
            colorCard = Color.WHITE;
            colorText = Color.rgb(23, 53, 46);
            colorMuted = Color.rgb(90, 114, 106);
            colorEmerald = Color.rgb(11, 107, 87);
            colorTeal = Color.rgb(14, 124, 102);
            colorGold = Color.rgb(201, 151, 28);
            colorChipBg = Color.rgb(227, 239, 234);
            colorBorder = Color.rgb(207, 224, 217);
        }
        colorHeaderText = Color.WHITE;
        colorHeaderMuted = Color.rgb(205, 232, 222);
    }

    // ---------- Bagian-bagian halaman ----------

    private LinearLayout buildHeaderCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{colorEmerald, colorTeal});
        bg.setCornerRadius(dp(20));
        card.setBackground(bg);
        card.setLayoutParams(cardParams());

        TextView title = new TextView(this);
        title.setText("PingMeteor");
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(colorHeaderText);
        card.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Panel globe + meteor keliling penanda ping");
        subtitle.setTextSize(13);
        subtitle.setTextColor(colorHeaderMuted);
        subtitle.setPadding(0, dp(2), 0, dp(10));
        card.addView(subtitle);

        panelStatusView = new TextView(this);
        panelStatusView.setTextSize(14);
        panelStatusView.setTypeface(Typeface.DEFAULT_BOLD);
        panelStatusView.setTextColor(colorHeaderText);
        card.addView(panelStatusView);

        resultView = new TextView(this);
        resultView.setTextSize(22);
        resultView.setTypeface(Typeface.DEFAULT_BOLD);
        resultView.setTextColor(colorGold);
        resultView.setPadding(0, dp(4), 0, 0);
        card.addView(resultView);

        statsView = new TextView(this);
        statsView.setTextSize(13);
        statsView.setTextColor(colorHeaderMuted);
        statsView.setPadding(0, dp(2), 0, dp(14));
        card.addView(statsView);

        startButton = new Button(this);
        startButton.setText("Mulai PingMeteor");
        stylePrimaryButton(startButton);
        startButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startOverlay();
            }
        });
        card.addView(startButton, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(10), 0, 0);

        Button stopButton = new Button(this);
        stopButton.setText("Berhenti");
        styleHeaderSecondaryButton(stopButton);
        stopButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PingControl.stop(MainActivity.this);
                toast("Sesi PingMeteor dimatikan; saklar otomatis tidak berubah");
                refreshStatus();
            }
        });
        row.addView(stopButton, weightedParams(0, dp(6)));

        Button testButton = new Button(this);
        testButton.setText("Tes Sekali");
        styleHeaderSecondaryButton(testButton);
        testButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                testOnce();
            }
        });
        row.addView(testButton, weightedParams(dp(6), 0));
        card.addView(row);
        return card;
    }

    private LinearLayout buildStatusCard() {
        LinearLayout card = card("Status");
        overlayValueView = statusRow(card, "Izin tampil di atas aplikasi");
        notifValueView = statusRow(card, "Izin notifikasi");
        autoValueView = statusRow(card, "Otomatis saat HP menyala");
        batteryValueView = statusRow(card, "Baterai tidak dibatasi");
        ramValueView = statusRow(card, "RAM proses (PSS)");

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        Button overlayButton = new Button(this);
        overlayButton.setText("Izin Overlay");
        styleSecondaryButton(overlayButton);
        overlayButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openOverlaySettings();
            }
        });
        row.addView(overlayButton, weightedParams(0,
                Build.VERSION.SDK_INT >= 33 ? dp(6) : 0));
        if (Build.VERSION.SDK_INT >= 33) {
            Button notifButton = new Button(this);
            notifButton.setText("Izin Notifikasi");
            styleSecondaryButton(notifButton);
            notifButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    requestNotificationPermission();
                }
            });
            row.addView(notifButton, weightedParams(dp(6), 0));
        }
        card.addView(row);
        return card;
    }

    private LinearLayout buildTargetCard(String savedTarget) {
        LinearLayout card = card("Target");
        targetInput = new EditText(this);
        targetInput.setText(savedTarget);
        targetInput.setHint("8.8.8.8");
        targetInput.setSingleLine(true);
        targetInput.setTextSize(16);
        targetInput.setTextColor(colorText);
        targetInput.setHintTextColor(colorMuted);
        targetInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        targetInput.setBackground(rounded(colorChipBg, colorBorder, 12));
        targetInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        targetInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start,
                                          int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start,
                                      int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refreshTargetChips();
            }
        });
        card.addView(targetInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50)));

        LinearLayout chips = chipRow();
        for (int i = 0; i < SettingsSelection.PRESET_TARGETS.length; i++) {
            final String preset = SettingsSelection.PRESET_TARGETS[i];
            Button chip = chipButton(preset, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    targetInput.setText(preset);
                    targetInput.setSelection(preset.length());
                }
            });
            targetChips.add(chip);
            chips.addView(chip, chipParams(i,
                    SettingsSelection.PRESET_TARGETS.length));
        }
        card.addView(chips);
        return card;
    }

    private LinearLayout buildMeasureCard() {
        LinearLayout card = card("Pengukuran");
        card.addView(fieldLabel("Mode"));
        LinearLayout modeRow = chipRow();
        for (int i = 0; i < SettingsSelection.MODE_VALUES.length; i++) {
            final int index = i;
            Button chip = chipButton(SettingsSelection.MODE_SHORT_LABELS[i],
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedMode = SettingsSelection.modeAt(index);
                            refreshModeChips();
                        }
                    });
            modeChips.add(chip);
            modeRow.addView(chip, chipParams(i,
                    SettingsSelection.MODE_VALUES.length));
        }
        card.addView(modeRow);

        card.addView(fieldLabel("Interval"));
        LinearLayout intervalRow = chipRow();
        for (int i = 0; i < SettingsSelection.INTERVALS_MS.length; i++) {
            final int index = i;
            Button chip = chipButton(SettingsSelection.intervalLabel(
                    SettingsSelection.INTERVALS_MS[i]),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedInterval = SettingsSelection.intervalAt(index);
                            refreshIntervalChips();
                        }
                    });
            intervalChips.add(chip);
            intervalRow.addView(chip, chipParams(i,
                    SettingsSelection.INTERVALS_MS.length));
        }
        card.addView(intervalRow);
        return card;
    }

    private LinearLayout buildPanelCard() {
        LinearLayout card = card("Tampilan Panel");

        panelSwitch = addSwitchRow(card, "Panel mengambang",
                selectedPanelEnabled, panelSwitchListener, 0);
        addHintText(card, "Panel globe + angka ms. Bisa dimatikan tanpa "
                + "mematikan meteor.");
        panelLockSwitch = addSwitchRow(card, "Kunci posisi panel",
                selectedPanelLocked, panelLockListener, 10);
        addHintText(card, "Saat terkunci panel tidak bisa digeser. Ketuk "
                + "detail dan tekan lama berhenti tetap berfungsi.");

        card.addView(fieldLabel("Ukuran panel"));
        // Empat ukuran dibuat dua baris agar teks tidak sempit di layar kecil.
        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout row = chipRow();
            for (int col = 0; col < 2; col++) {
                int position = rowIndex * 2 + col;
                final int size = PanelStyle.sizeAtPosition(position);
                String label = SettingsSelection.sizeChipLabel(size);
                if (size == PanelStyle.SIZE_SUPER_MIKRO) {
                    label = "Super Mikro ★";
                }
                Button chip = chipButton(label, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        selectedSize = size;
                        refreshSizeChips();
                        applySelectedStyleLive();
                    }
                });
                sizeChips.add(chip);
                row.addView(chip, chipParams(col, 2));
            }
            card.addView(row);
        }

        card.addView(fieldLabel("Kepekatan latar"));
        LinearLayout alphaRow = chipRow();
        String[] alphaLabels = {"55%", "75%", "90%"};
        for (int i = 0; i < PanelStyle.ALPHA_PERCENTS.length; i++) {
            final int index = i;
            Button chip = chipButton(alphaLabels[i],
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedAlpha = SettingsSelection.alphaAt(index);
                            refreshAlphaChips();
                            applySelectedStyleLive();
                        }
                    });
            alphaChips.add(chip);
            alphaRow.addView(chip, chipParams(i,
                    PanelStyle.ALPHA_PERCENTS.length));
        }
        card.addView(alphaRow);

        lineSwitch = addSwitchRow(card, "Meteor keliling",
                selectedLineEnabled, lineSwitchListener, 12);
        addHintText(card, "Meteor transparan mengelilingi tepi layar "
                + "searah jarum jam, tidak bisa digeser. Berjalan saat ping "
                + "berhasil, hilang saat ping gagal. Bisa hidup tanpa panel.");

        card.addView(fieldLabel("Jumlah meteor"));
        LinearLayout countRow = new LinearLayout(this);
        countRow.setOrientation(LinearLayout.HORIZONTAL);
        countRow.setGravity(Gravity.CENTER_VERTICAL);
        Button minusButton = chipButton("−", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setSelectedMeteorCount(SettingsSelection.stepMeteorCount(
                        selectedMeteorCount, -1), true);
            }
        });
        countRow.addView(minusButton, chipParams(0, 3));
        meteorCountValueView = new TextView(this);
        meteorCountValueView.setGravity(Gravity.CENTER);
        meteorCountValueView.setTextSize(16);
        meteorCountValueView.setTypeface(Typeface.DEFAULT_BOLD);
        meteorCountValueView.setTextColor(colorText);
        meteorCountValueView.setText(SettingsSelection.meteorCountLabel(
                selectedMeteorCount));
        countRow.addView(meteorCountValueView, chipParams(1, 3));
        Button plusButton = chipButton("+", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setSelectedMeteorCount(SettingsSelection.stepMeteorCount(
                        selectedMeteorCount, 1), true);
            }
        });
        countRow.addView(plusButton, chipParams(2, 3));
        card.addView(countRow);

        meteorCountSeekBar = new SeekBar(this);
        meteorCountSeekBar.setMax(PanelStyle.MAX_METEOR_COUNT
                - PanelStyle.MIN_METEOR_COUNT);
        meteorCountSeekBar.setProgress(
                SettingsSelection.meteorProgressForCount(
                        selectedMeteorCount));
        meteorCountSeekBar.setPadding(dp(8), dp(4), dp(8), 0);
        meteorCountSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar,
                                                  int progress,
                                                  boolean fromUser) {
                        if (fromUser) {
                            setSelectedMeteorCount(
                                    SettingsSelection
                                            .meteorCountAtProgress(progress),
                                    false);
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                        applySelectedStyleLive();
                    }
                });
        card.addView(meteorCountSeekBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        card.addView(fieldLabel("Warna meteor"));
        for (int rowIndex = 0; rowIndex < 2; rowIndex++) {
            LinearLayout row = chipRow();
            for (int col = 0; col < 4; col++) {
                final int preset = rowIndex * 4 + col;
                Button chip = chipButton(
                        SettingsSelection.METEOR_COLOR_LABELS[preset],
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                selectedMeteorColorPreset = preset;
                                selectedMeteorColorHue =
                                        PanelStyle.METEOR_COLOR_PRESET_HUES[
                                                preset];
                                if (meteorHueSeekBar != null) {
                                    meteorHueSeekBar.setProgress(
                                            selectedMeteorColorHue);
                                }
                                refreshMeteorColorControls();
                                applySelectedStyleLive();
                            }
                        });
                meteorColorChips.add(chip);
                row.addView(chip, chipParams(col, 4));
            }
            card.addView(row);
        }

        meteorHueValueView = new TextView(this);
        meteorHueValueView.setTextSize(13);
        meteorHueValueView.setTypeface(Typeface.DEFAULT_BOLD);
        meteorHueValueView.setPadding(0, dp(8), 0, 0);
        card.addView(meteorHueValueView);
        meteorHueSeekBar = new SeekBar(this);
        meteorHueSeekBar.setMax(359);
        meteorHueSeekBar.setProgress(PanelStyle.normalizeMeteorHue(
                selectedMeteorColorHue));
        meteorHueSeekBar.setPadding(dp(8), dp(4), dp(8), 0);
        meteorHueSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    @Override
                    public void onProgressChanged(SeekBar seekBar,
                                                  int progress,
                                                  boolean fromUser) {
                        if (fromUser) {
                            selectedMeteorColorPreset =
                                    PanelStyle.METEOR_COLOR_CUSTOM;
                            selectedMeteorColorHue =
                                    PanelStyle.normalizeMeteorHue(progress);
                            refreshMeteorColorControls();
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                        applySelectedStyleLive();
                    }
                });
        card.addView(meteorHueSeekBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        card.addView(fieldLabel("Ketebalan meteor"));
        LinearLayout lineThicknessRow = chipRow();
        for (int i = 0; i < PanelStyle.LINE_THICKNESS_DP.length; i++) {
            final int index = i;
            Button chip = chipButton(SettingsSelection.lineThicknessLabel(
                    PanelStyle.LINE_THICKNESS_DP[i]),
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            selectedLineThickness =
                                    SettingsSelection.lineThicknessAt(index);
                            refreshLineThicknessChips();
                            applySelectedStyleLive();
                        }
                    });
            lineThicknessChips.add(chip);
            lineThicknessRow.addView(chip, chipParams(i,
                    PanelStyle.LINE_THICKNESS_DP.length));
        }
        card.addView(lineThicknessRow);
        return card;
    }

    private LinearLayout buildAutoCard() {
        LinearLayout card = card("Otomatis & Baterai");

        LinearLayout switchRow = new LinearLayout(this);
        switchRow.setOrientation(LinearLayout.HORIZONTAL);
        switchRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView switchLabel = new TextView(this);
        switchLabel.setText("Otomatis saat HP menyala");
        switchLabel.setTextSize(15);
        switchLabel.setTextColor(colorText);
        switchRow.addView(switchLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        autoSwitch = new Switch(this);
        autoSwitch.setChecked(PingControl.isAutoEnabled(this));
        autoSwitch.setOnCheckedChangeListener(autoSwitchListener);
        switchRow.addView(autoSwitch);
        card.addView(switchRow);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(12), 0, 0);
        Button batteryButton = new Button(this);
        batteryButton.setText("Atur Baterai");
        styleSecondaryButton(batteryButton);
        batteryButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openBatterySettings();
            }
        });
        row.addView(batteryButton, weightedParams(0, dp(6)));
        Button appInfoButton = new Button(this);
        appInfoButton.setText("Info Aplikasi");
        styleSecondaryButton(appInfoButton);
        appInfoButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAppInfo();
            }
        });
        row.addView(appInfoButton, weightedParams(dp(6), 0));
        card.addView(row);
        return card;
    }

    private LinearLayout buildHelpCard() {
        LinearLayout card = card(null);
        helpToggleView = new TextView(this);
        helpToggleView.setTextSize(16);
        helpToggleView.setTypeface(Typeface.DEFAULT_BOLD);
        helpToggleView.setTextColor(colorText);
        helpToggleView.setPadding(0, dp(2), 0, dp(2));
        helpToggleView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                helpOpen = !helpOpen;
                helpBodyView.setVisibility(helpOpen ? View.VISIBLE : View.GONE);
                updateHelpToggleText();
            }
        });
        card.addView(helpToggleView);
        updateHelpToggleText();

        helpBodyView = new TextView(this);
        helpBodyView.setTextSize(13);
        helpBodyView.setTextColor(colorMuted);
        helpBodyView.setPadding(0, dp(10), 0, 0);
        helpBodyView.setVisibility(View.GONE);
        helpBodyView.setText(helpText());
        card.addView(helpBodyView);
        return card;
    }

    private void updateHelpToggleText() {
        helpToggleView.setText(helpOpen
                ? "Bantuan & penjelasan  ▾" : "Bantuan & penjelasan  ▸");
    }

    private String helpText() {
        return "Panel berada tepat di bawah status bar; aplikasi biasa tidak "
                + "bisa masuk ke dalam status bar atau persis di samping ikon "
                + "VPN. PingMeteor aplikasi terpisah dari Ping, jadi izin tampil di "
                + "atas aplikasi lain harus diberikan lagi sekali.\n\n"
                + "Cara pakai:\n"
                + "1. Beri izin “Tampil di atas aplikasi lain” sekali — izin "
                + "ini yang membuat panel dan meteor bisa melayang di atas "
                + "game/browser.\n"
                + "2. Biarkan saklar “Otomatis saat HP menyala” aktif. PingMeteor "
                + "akan menyala sendiri setelah booting/update dan saat "
                + "aplikasi dibuka, selama panel atau meteor aktif. Pertama "
                + "kali tetap buka aplikasi sekali untuk izin overlay dan "
                + "notifikasi. Tekan lama panel atau tombol Berhenti hanya "
                + "mematikan sesi ini; saklar "
                + "otomatis tetap aktif sampai kamu mematikannya di sini. "
                + "Tile “PingMeteor” juga bisa ditambahkan ke panel Pengaturan "
                + "Cepat. Di realme/ColorOS, aktifkan juga autostart PingMeteor "
                + "dan atur baterai ke “Tidak dibatasi” bila panel tidak "
                + "muncul.\n"
                + "3. Isi target dan interval (bawaan instalasi baru 2 "
                + "detik); tekan Mulai hanya bila ingin menyalakan sekarang "
                + "atau menerapkan pengaturan baru.\n"
                + "4. Saklar Panel mengambang dan Meteor keliling terpisah: "
                + "salah satu bisa mati sementara yang lain tetap jalan. "
                + "Bila keduanya dimatikan saat PingMeteor berjalan, tidak ada "
                + "visual mengambang tetapi ping tetap siap dan notifikasi "
                + "menunjukkan cara menyalakan lagi atau Berhenti. Panel "
                + "mikro hanya menampilkan globe kecil berputar dan angka ms, "
                + "tanpa tanda ×. Ketuk panel untuk detail, ketuk lagi untuk "
                + "menutup. Geser untuk memindah; tekan lama panel (jari "
                + "diam) untuk berhenti sesi ini. Aktifkan Kunci posisi panel "
                + "bila panel tidak boleh bergeser; ketuk dan tekan lama "
                + "tetap berfungsi.\n"
                + "5. Ukuran panel (termasuk Super Mikro ★, yang paling "
                + "kecil, kira-kira 44x14 dp untuk globe + 66ms) dan "
                + "kepekatan latar langsung berubah bila panel sedang "
                + "berjalan. Mengganti target/mode/interval lalu menekan "
                + "Mulai lagi akan menerapkan pengaturan baru dan mengulang "
                + "statistik.\n"
                + "6. Meteor keliling berupa 1–20 meteor transparan yang "
                + "tersebar merata mengelilingi tepi area aman layar dan "
                + "tidak bisa digeser. Tepi atasnya tepat di bawah status "
                + "bar (bukan di dalamnya). Kepala terang dan ekor gradasi "
                + "berjalan searah jarum jam: atas kiri ke kanan, kanan atas "
                + "ke bawah, bawah kanan ke kiri, lalu kiri bawah ke atas, "
                + "saat ping terakhir berhasil, lalu hilang sepenuhnya saat "
                + "ping timeout/gagal. Jumlah, warna siap pakai "
                + "(hijau/toska/biru/ungu/pink/oranye/emas/putih), geseran "
                + "hue khusus, dan ketebalan (bawaan paling kecil 2 dp) ada "
                + "di kartu Tampilan Panel dan langsung berlaku.\n\n"
                + "Arti warna globe: hijau <50 ms, kuning 50–119 ms, oranye "
                + "≥120 ms, merah timeout/gagal, abu-abu saat awal "
                + "memeriksa.\n\n"
                + "Mode Otomatis (anti-timeout VPN): ICMP dicoba dulu. Server "
                + "VPN sering memblokir ICMP sehingga ping timeout walau "
                + "internet jalan; setelah 3 kali gagal beruntun aplikasi "
                + "pindah ke TCP connect (port 53 untuk 8.8.8.8/1.1.1.1, "
                + "port 443 untuk target lain) yang diteruskan VPN, dan "
                + "menetap di TCP selama sesi itu supaya tidak bolak-balik. "
                + "Statistik direset saat metode berganti. Angka TCP "
                + "mengukur waktu sambung lewat VPN, jadi bisa lebih besar "
                + "dari ICMP — itu normal, bukan error. Mulai/Terapkan lagi "
                + "untuk mencoba ICMP dari awal.\n\n"
                + "RAM proses (PSS) adalah RAM proses Android-nya, bukan "
                + "ukuran file APK. Angka naik saat halaman pengaturan "
                + "dibuka dan turun setelah panel jalan sendiri.\n\n"
                + "Catatan: panel tidak tampil di beberapa layar sistem "
                + "(mis. layar izin). Android/ColorOS tetap bisa "
                + "menghentikan layanan bila autostart/baterai dibatasi atau "
                + "aplikasi dipaksa berhenti dari Pengaturan; setelah Paksa "
                + "Berhenti, buka aplikasi sekali lagi.";
    }

    // ---------- Pembantu tampilan ----------

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(14);
        return params;
    }

    private LinearLayout card(String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.setBackground(rounded(colorCard, colorBorder, 18));
        card.setLayoutParams(cardParams());
        if (title != null) {
            TextView titleView = new TextView(this);
            titleView.setText(title);
            titleView.setTextSize(16);
            titleView.setTypeface(Typeface.DEFAULT_BOLD);
            titleView.setTextColor(colorText);
            titleView.setPadding(0, 0, 0, dp(10));
            card.addView(titleView);
        }
        return card;
    }

    private Switch addSwitchRow(LinearLayout card, String label,
                                boolean checked,
                                CompoundButton.OnCheckedChangeListener listener,
                                int topPaddingDp) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(topPaddingDp), 0, 0);
        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(15);
        labelView.setTypeface(Typeface.DEFAULT_BOLD);
        labelView.setTextColor(colorText);
        row.addView(labelView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch switchView = new Switch(this);
        switchView.setChecked(checked);
        switchView.setOnCheckedChangeListener(listener);
        row.addView(switchView);
        card.addView(row);
        return switchView;
    }

    private void addHintText(LinearLayout card, String text) {
        TextView hint = new TextView(this);
        hint.setText(text);
        hint.setTextSize(12);
        hint.setTextColor(colorMuted);
        hint.setPadding(0, dp(2), 0, 0);
        card.addView(hint);
    }

    private void setSelectedMeteorCount(int count, boolean applyLive) {
        selectedMeteorCount = PanelStyle.normalizeMeteorCount(count);
        if (meteorCountValueView != null) {
            meteorCountValueView.setText(
                    SettingsSelection.meteorCountLabel(selectedMeteorCount));
        }
        if (meteorCountSeekBar != null
                && meteorCountSeekBar.getProgress()
                != SettingsSelection.meteorProgressForCount(
                selectedMeteorCount)) {
            meteorCountSeekBar.setProgress(
                    SettingsSelection.meteorProgressForCount(
                            selectedMeteorCount));
        }
        if (applyLive) applySelectedStyleLive();
    }

    private TextView fieldLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(colorMuted);
        tv.setPadding(0, dp(8), 0, dp(6));
        return tv;
    }

    private TextView statusRow(LinearLayout card, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(3), 0, dp(3));
        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextSize(14);
        labelView.setTextColor(colorMuted);
        row.addView(labelView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView valueView = new TextView(this);
        valueView.setTextSize(14);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(colorText);
        valueView.setGravity(Gravity.END);
        row.addView(valueView);
        card.addView(row);
        return valueView;
    }

    private LinearLayout chipRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(2), 0, dp(2));
        return row;
    }

    private LinearLayout.LayoutParams chipParams(int index, int count) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, dp(42), 1f);
        if (index > 0) params.leftMargin = dp(4);
        if (index < count - 1) params.rightMargin = dp(4);
        return params;
    }

    private LinearLayout.LayoutParams weightedParams(int leftMargin,
                                                      int rightMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, dp(46), 1f);
        params.leftMargin = leftMargin;
        params.rightMargin = rightMargin;
        return params;
    }

    private Button chipButton(String text, View.OnClickListener listener) {
        Button chip = new Button(this);
        chip.setText(text);
        chip.setTextSize(13);
        chip.setAllCaps(false);
        chip.setMinWidth(0);
        chip.setMinimumWidth(0);
        chip.setPadding(dp(4), 0, dp(4), 0);
        chip.setOnClickListener(listener);
        return chip;
    }

    private void styleChip(Button chip, boolean selected) {
        if (selected) {
            chip.setBackground(rounded(colorEmerald, colorEmerald, 21));
            chip.setTextColor(Color.WHITE);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
        } else {
            chip.setBackground(rounded(colorChipBg, colorBorder, 21));
            chip.setTextColor(colorText);
            chip.setTypeface(Typeface.DEFAULT);
        }
    }

    private void stylePrimaryButton(Button button) {
        button.setTextSize(16);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);
        button.setTextColor(Color.rgb(26, 36, 16));
        button.setBackground(rounded(colorGold, colorGold, 14));
    }

    private void styleHeaderSecondaryButton(Button button) {
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTextColor(colorHeaderText);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(46, 255, 255, 255));
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.argb(120, 255, 255, 255));
        button.setBackground(bg);
    }

    private void styleSecondaryButton(Button button) {
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTextColor(colorEmerald);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setBackground(rounded(colorChipBg, colorBorder, 12));
    }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radiusDp));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void refreshAllChips() {
        refreshTargetChips();
        refreshModeChips();
        refreshIntervalChips();
        refreshSizeChips();
        refreshAlphaChips();
        refreshLineThicknessChips();
        refreshMeteorColorControls();
    }

    private void refreshTargetChips() {
        int selected = targetInput == null ? -1
                : SettingsSelection.presetIndex(
                targetInput.getText().toString());
        for (int i = 0; i < targetChips.size(); i++) {
            styleChip(targetChips.get(i), i == selected);
        }
    }

    private void refreshModeChips() {
        int selected = SettingsSelection.modeIndex(selectedMode);
        for (int i = 0; i < modeChips.size(); i++) {
            styleChip(modeChips.get(i), i == selected);
        }
    }

    private void refreshIntervalChips() {
        int selected = SettingsSelection.intervalIndex(selectedInterval);
        for (int i = 0; i < intervalChips.size(); i++) {
            styleChip(intervalChips.get(i), i == selected);
        }
    }

    private void refreshSizeChips() {
        int selected = PanelStyle.positionForSize(selectedSize);
        for (int i = 0; i < sizeChips.size(); i++) {
            styleChip(sizeChips.get(i), i == selected);
        }
    }

    private void refreshAlphaChips() {
        int selected = SettingsSelection.alphaIndex(selectedAlpha);
        for (int i = 0; i < alphaChips.size(); i++) {
            styleChip(alphaChips.get(i), i == selected);
        }
    }

    private void refreshLineThicknessChips() {
        int selected = SettingsSelection.lineThicknessIndex(
                selectedLineThickness);
        for (int i = 0; i < lineThicknessChips.size(); i++) {
            styleChip(lineThicknessChips.get(i), i == selected);
        }
    }

    private void refreshMeteorColorControls() {
        for (int i = 0; i < meteorColorChips.size(); i++) {
            Button chip = meteorColorChips.get(i);
            boolean selected = i == selectedMeteorColorPreset;
            int rgb = PanelStyle.meteorColorRgb(
                    PanelStyle.METEOR_COLOR_PRESET_HUES[i],
                    PanelStyle.METEOR_COLOR_PRESET_SATURATIONS[i], 0.25f);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.argb(selected ? 105 : 42,
                    Color.red(rgb), Color.green(rgb), Color.blue(rgb)));
            bg.setCornerRadius(dp(21));
            bg.setStroke(dp(selected ? 3 : 1),
                    selected ? colorGold : colorBorder);
            chip.setBackground(bg);
            chip.setTextColor(colorText);
            chip.setTypeface(selected
                    ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        if (meteorHueValueView != null) {
            boolean custom = selectedMeteorColorPreset
                    == PanelStyle.METEOR_COLOR_CUSTOM;
            meteorHueValueView.setText(custom
                    ? SettingsSelection.meteorHueLabel(
                    selectedMeteorColorHue)
                    : "Geser untuk warna khusus");
            int rgb = PanelStyle.meteorColorRgb(
                    PanelStyle.meteorColorHue(selectedMeteorColorPreset,
                            selectedMeteorColorHue),
                    PanelStyle.meteorColorSaturation(
                            selectedMeteorColorPreset), 0.35f);
            meteorHueValueView.setTextColor(Color.rgb(
                    Color.red(rgb), Color.green(rgb), Color.blue(rgb)));
        }
    }

    // ---------- Perilaku lama yang dipertahankan ----------

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openedForOverlayPermission = intent != null
                && intent.getBooleanExtra(
                PingControl.EXTRA_OPEN_OVERLAY_SETTINGS, false);
        if (openedForOverlayPermission && !Settings.canDrawOverlays(this)) {
            openOverlaySettings();
        } else {
            maybeAutoStart();
        }
    }

    private void maybeAutoStart() {
        if (!PanelStyle.anyVisualEnabled(
                selectedPanelEnabled, selectedLineEnabled)) {
            return;
        }
        if (!AutoStartPolicy.shouldStartOnOpen(
                PingControl.isAutoEnabled(this),
                Settings.canDrawOverlays(this), autoStartAttempted)) {
            return;
        }
        autoStartAttempted = true;
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        }
        if (!OverlayService.running) {
            PingControl.start(this);
        }
    }

    private void openBatterySettings() {
        try {
            startActivity(new Intent(
                    Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            toast("Cari PingMeteor, lalu pilih Tidak dibatasi");
        } catch (RuntimeException e) {
            openAppInfo();
        }
    }

    private void openAppInfo() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
        toast("Cari menu Autostart/Baterai untuk PingMeteor");
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }

    /**
     * Simpan tampilan pilihan dan terapkan seketika ke PingMeteor yang
     * berjalan, tanpa memulai ulang sesi ping/statistik.
     */
    private void applySelectedStyleLive() {
        SharedPreferences prefs = getSharedPreferences(
                OverlayService.PREFS, MODE_PRIVATE);
        int savedSize = PanelStyle.normalizeSize(prefs.getInt(
                OverlayService.KEY_SIZE, PanelStyle.DEFAULT_SIZE));
        int savedAlpha = PanelStyle.normalizeAlphaPercent(prefs.getInt(
                OverlayService.KEY_ALPHA, PanelStyle.DEFAULT_ALPHA_PERCENT));
        boolean savedPanelEnabled = prefs.getBoolean(
                OverlayService.KEY_PANEL_ENABLED,
                PanelStyle.DEFAULT_PANEL_ENABLED);
        boolean savedPanelLocked = prefs.getBoolean(
                OverlayService.KEY_PANEL_LOCKED,
                PanelStyle.DEFAULT_PANEL_LOCKED);
        boolean savedLineEnabled = prefs.getBoolean(
                OverlayService.KEY_LINE_ENABLED,
                PanelStyle.DEFAULT_LINE_ENABLED);
        int savedLineThickness = PanelStyle.normalizeLineThicknessDp(
                prefs.getInt(OverlayService.KEY_LINE_THICKNESS_DP,
                        PanelStyle.DEFAULT_LINE_THICKNESS_DP));
        int savedMeteorCount = PanelStyle.normalizeMeteorCount(
                prefs.getInt(OverlayService.KEY_METEOR_COUNT,
                        PanelStyle.DEFAULT_METEOR_COUNT));
        int savedMeteorColorPreset =
                PanelStyle.normalizeMeteorColorPreset(prefs.getInt(
                        OverlayService.KEY_METEOR_COLOR_PRESET,
                        PanelStyle.DEFAULT_METEOR_COLOR_PRESET));
        int savedMeteorColorHue = PanelStyle.normalizeMeteorHue(
                prefs.getInt(OverlayService.KEY_METEOR_COLOR_HUE,
                        PanelStyle.DEFAULT_METEOR_COLOR_HUE));
        if (selectedSize == savedSize && selectedAlpha == savedAlpha
                && selectedPanelEnabled == savedPanelEnabled
                && selectedPanelLocked == savedPanelLocked
                && selectedLineEnabled == savedLineEnabled
                && selectedLineThickness == savedLineThickness
                && selectedMeteorCount == savedMeteorCount
                && selectedMeteorColorPreset == savedMeteorColorPreset
                && selectedMeteorColorHue == savedMeteorColorHue) return;
        prefs.edit()
                .putInt(OverlayService.KEY_SIZE, selectedSize)
                .putInt(OverlayService.KEY_ALPHA, selectedAlpha)
                .putBoolean(OverlayService.KEY_PANEL_ENABLED,
                        selectedPanelEnabled)
                .putBoolean(OverlayService.KEY_PANEL_LOCKED,
                        selectedPanelLocked)
                .putBoolean(OverlayService.KEY_LINE_ENABLED,
                        selectedLineEnabled)
                .putInt(OverlayService.KEY_LINE_THICKNESS_DP,
                        selectedLineThickness)
                .putInt(OverlayService.KEY_METEOR_COUNT,
                        selectedMeteorCount)
                .putInt(OverlayService.KEY_METEOR_COLOR_PRESET,
                        selectedMeteorColorPreset)
                .putInt(OverlayService.KEY_METEOR_COLOR_HUE,
                        selectedMeteorColorHue)
                .apply();
        if (!OverlayService.running) return;
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction(OverlayService.ACTION_APPLY_STYLE);
        intent.putExtra(OverlayService.EXTRA_SIZE, selectedSize);
        intent.putExtra(OverlayService.EXTRA_ALPHA, selectedAlpha);
        intent.putExtra(OverlayService.EXTRA_PANEL_ENABLED,
                selectedPanelEnabled);
        intent.putExtra(OverlayService.EXTRA_PANEL_LOCKED,
                selectedPanelLocked);
        intent.putExtra(OverlayService.EXTRA_LINE_ENABLED,
                selectedLineEnabled);
        intent.putExtra(OverlayService.EXTRA_LINE_THICKNESS_DP,
                selectedLineThickness);
        intent.putExtra(OverlayService.EXTRA_METEOR_COUNT,
                selectedMeteorCount);
        intent.putExtra(OverlayService.EXTRA_METEOR_COLOR_PRESET,
                selectedMeteorColorPreset);
        intent.putExtra(OverlayService.EXTRA_METEOR_COLOR_HUE,
                selectedMeteorColorHue);
        try {
            startForegroundService(intent);
        } catch (RuntimeException ignored) {
            // Pilihan sudah tersimpan; sesi berikutnya akan memakainya.
        }
    }

    private String readTargetOrToast() {
        String target = targetInput.getText().toString().trim();
        String error = PingEngine.validateTarget(target);
        if (error != null) {
            toast(error);
            return null;
        }
        return target;
    }

    private void saveSettings(String target, int intervalMs, String mode,
                              int size, int alphaPercent,
                              boolean panelEnabled, boolean panelLocked,
                              boolean lineEnabled, int lineThicknessDp,
                              int meteorCount, int meteorColorPreset,
                              int meteorColorHue) {
        getSharedPreferences(OverlayService.PREFS, MODE_PRIVATE).edit()
                .putString(OverlayService.KEY_TARGET, target)
                .putInt(OverlayService.KEY_INTERVAL, intervalMs)
                .putString(OverlayService.KEY_MODE, mode)
                .putInt(OverlayService.KEY_SIZE, size)
                .putInt(OverlayService.KEY_ALPHA, alphaPercent)
                .putBoolean(OverlayService.KEY_PANEL_ENABLED, panelEnabled)
                .putBoolean(OverlayService.KEY_PANEL_LOCKED, panelLocked)
                .putBoolean(OverlayService.KEY_LINE_ENABLED, lineEnabled)
                .putInt(OverlayService.KEY_LINE_THICKNESS_DP, lineThicknessDp)
                .putInt(OverlayService.KEY_METEOR_COUNT, meteorCount)
                .putInt(OverlayService.KEY_METEOR_COLOR_PRESET,
                        meteorColorPreset)
                .putInt(OverlayService.KEY_METEOR_COLOR_HUE, meteorColorHue)
                .apply();
    }

    private void openOverlaySettings() {
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
        toast("Aktifkan izin untuk PingMeteor, lalu kembali ke sini");
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        } else {
            toast("Izin notifikasi sudah aktif");
        }
    }

    private void startOverlay() {
        String target = readTargetOrToast();
        if (target == null) return;
        if (!PanelStyle.anyVisualEnabled(
                selectedPanelEnabled, selectedLineEnabled)) {
            toast("Nyalakan Panel mengambang atau Meteor keliling dulu ya");
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            toast("Beri izin tampil di atas aplikasi lain dulu ya");
            openOverlaySettings();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    REQ_NOTIFICATIONS);
        }
        saveSettings(target, selectedInterval, selectedMode,
                selectedSize, selectedAlpha,
                selectedPanelEnabled, selectedPanelLocked,
                selectedLineEnabled, selectedLineThickness,
                selectedMeteorCount, selectedMeteorColorPreset,
                selectedMeteorColorHue);
        autoStartAttempted = true;
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction(OverlayService.ACTION_START);
        intent.putExtra(OverlayService.EXTRA_TARGET, target);
        intent.putExtra(OverlayService.EXTRA_INTERVAL_MS, selectedInterval);
        intent.putExtra(OverlayService.EXTRA_MODE, selectedMode);
        intent.putExtra(OverlayService.EXTRA_SIZE, selectedSize);
        intent.putExtra(OverlayService.EXTRA_ALPHA, selectedAlpha);
        intent.putExtra(OverlayService.EXTRA_PANEL_ENABLED,
                selectedPanelEnabled);
        intent.putExtra(OverlayService.EXTRA_PANEL_LOCKED,
                selectedPanelLocked);
        intent.putExtra(OverlayService.EXTRA_LINE_ENABLED,
                selectedLineEnabled);
        intent.putExtra(OverlayService.EXTRA_LINE_THICKNESS_DP,
                selectedLineThickness);
        intent.putExtra(OverlayService.EXTRA_METEOR_COUNT,
                selectedMeteorCount);
        intent.putExtra(OverlayService.EXTRA_METEOR_COLOR_PRESET,
                selectedMeteorColorPreset);
        intent.putExtra(OverlayService.EXTRA_METEOR_COLOR_HUE,
                selectedMeteorColorHue);
        startForegroundService(intent);
        toast("PingMeteor jalan: " + target + " tiap "
                + SettingsSelection.intervalLabel(selectedInterval) + " ("
                + PingEngine.modeLabel(selectedMode) + ")");
        // PingMeteor sudah jalan di service: tutup halaman ini supaya Activity
        // tidak tertahan di RAM. Pengaturan tetap bisa dibuka lagi dari
        // ikon aplikasi, tile, atau notifikasi. Bila izin notifikasi masih
        // diminta, tetap di sini agar dialognya tidak ikut tertutup.
        if (Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            finish();
        }
    }

    private void testOnce() {
        final String target = readTargetOrToast();
        if (target == null || testBusy) return;
        final String mode = selectedMode;
        testBusy = true;
        testLast = "Menguji " + target + "…";
        refreshStatus();
        new Thread(null, new Runnable() {
            @Override
            public void run() {
                final PingEngine.Result result =
                        PingEngine.pingOnceMode(target, 3000, mode);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        testBusy = false;
                        if (!result.method.equals(testMethod)) {
                            // Metode berganti: jangan campur statistik.
                            testStats.reset();
                            testMethod = result.method;
                        }
                        testStats.add(result);
                        testLast = target + " → " + result.display()
                                + " (" + result.methodLabel() + ")";
                        refreshStatus();
                    }
                });
            }
        }, "bozz-ping-test", 256 * 1024).start();
    }

    private static String setTextIfChanged(TextView view, String last, String text) {
        if (!text.equals(last)) {
            view.setText(text);
            return text;
        }
        return last;
    }

    private void refreshStatus() {
        if (panelStatusView == null) return;
        boolean overlayOk = Settings.canDrawOverlays(this);
        String notif = "tidak perlu";
        if (Build.VERSION.SDK_INT >= 33) {
            notif = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED ? "aktif" : "belum";
        }
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean batteryUnrestricted = pm != null
                && pm.isIgnoringBatteryOptimizations(getPackageName());
        boolean autoEnabled = PingControl.isAutoEnabled(this);

        setTextIfChanged(overlayValueView, overlayValueView.getText().toString(),
                overlayOk ? "aktif" : "BELUM aktif");
        overlayValueView.setTextColor(overlayOk ? colorTeal : colorGold);
        setTextIfChanged(notifValueView, notifValueView.getText().toString(),
                notif);
        setTextIfChanged(autoValueView, autoValueView.getText().toString(),
                autoEnabled ? "aktif" : "mati");
        setTextIfChanged(batteryValueView, batteryValueView.getText().toString(),
                batteryUnrestricted ? "ya" : "belum");
        if (autoSwitch != null && autoSwitch.isChecked() != autoEnabled) {
            // Samakan saklar tanpa memicu toast/aksi pengguna.
            autoSwitch.setOnCheckedChangeListener(null);
            autoSwitch.setChecked(autoEnabled);
            autoSwitch.setOnCheckedChangeListener(autoSwitchListener);
        }

        String visualStatus;
        if (!OverlayService.running) {
            visualStatus = "○ PingMeteor mati";
        } else if (selectedPanelEnabled && selectedLineEnabled) {
            visualStatus = "● Panel + " + selectedMeteorCount + " meteor jalan";
        } else if (selectedPanelEnabled) {
            visualStatus = "● Panel jalan";
        } else if (selectedLineEnabled) {
            visualStatus = "● " + selectedMeteorCount + " meteor jalan";
        } else {
            visualStatus = "● PingMeteor siap — panel & meteor mati";
        }
        lastPanelStatusText = setTextIfChanged(panelStatusView,
                lastPanelStatusText,
                OverlayService.running
                        ? visualStatus + " — " + OverlayService.currentTarget
                        + " • " + PingEngine.modeLabel(OverlayService.currentMode)
                        : visualStatus);
        String startLabel = OverlayService.running
                ? "Terapkan Pengaturan Baru" : "Mulai PingMeteor";
        if (!startLabel.equals(startButton.getText().toString())) {
            startButton.setText(startLabel);
        }

        // RAM proses asli (PSS), diperbarui hemat: paling cepat tiap 4 detik
        // dan hanya saat halaman ini terlihat.
        long now = System.currentTimeMillis();
        if (now - lastRamUpdate >= 4000) {
            lastRamUpdate = now;
            Debug.getMemoryInfo(memoryInfo);
            lastRamText = setTextIfChanged(ramValueView, lastRamText,
                    PingEngine.formatPssMb(memoryInfo.getTotalPss()));
        }

        if (OverlayService.running) {
            lastResultText = setTextIfChanged(resultView, lastResultText,
                    "Terakhir: " + OverlayService.lastDisplay
                    + (OverlayService.lastMethod.isEmpty()
                    ? "" : " (" + OverlayService.lastMethod + ")"));
            lastStatsText = setTextIfChanged(statsView, lastStatsText,
                    OverlayService.statsSummary);
        } else {
            lastResultText = setTextIfChanged(resultView, lastResultText, testLast);
            lastStatsText = setTextIfChanged(statsView, lastStatsText,
                    testStats.summary());
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        lastRamUpdate = 0;
        handler.post(refresher);
        maybeAutoStart();
        refreshStatus();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresher);
        super.onPause();
    }
}
