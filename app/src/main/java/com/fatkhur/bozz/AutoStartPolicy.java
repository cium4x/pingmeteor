package com.fatkhur.bozz;

/** Keputusan murni untuk auto-start, dipisah agar bisa diuji di JVM. */
public final class AutoStartPolicy {

    public enum Decision {
        START,
        NOTIFY_PERMISSION,
        DO_NOTHING
    }

    public static final String ACTION_QUICKBOOT_POWERON =
            "android.intent.action.QUICKBOOT_POWERON";

    private AutoStartPolicy() {
    }

    public static boolean isSupportedEvent(String action) {
        return "android.intent.action.BOOT_COMPLETED".equals(action)
                || "android.intent.action.MY_PACKAGE_REPLACED".equals(action)
                || ACTION_QUICKBOOT_POWERON.equals(action);
    }

    public static Decision decideForEvent(String action, boolean autoEnabled,
                                          boolean overlayGranted) {
        if (!isSupportedEvent(action) || !autoEnabled) {
            return Decision.DO_NOTHING;
        }
        return overlayGranted ? Decision.START : Decision.NOTIFY_PERMISSION;
    }

    public static boolean shouldStartOnOpen(boolean autoEnabled,
                                            boolean overlayGranted,
                                            boolean alreadyAttempted) {
        return autoEnabled && overlayGranted && !alreadyAttempted;
    }
}
