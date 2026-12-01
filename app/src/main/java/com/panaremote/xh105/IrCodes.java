package com.panaremote.xh105;

import android.content.SharedPreferences;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Code table for the Panasonic SC-XH105 remote (N2QAYB000974 style layout).
 *
 * Panasonic codes are "device.subdevice : function".
 * The theater system answers to two device groups:
 *   DVD  = 176.0  (disc playback, menus, numbers)   - Panasonic DVD standard
 *   AMP  = 160.0  (volume, mute, sources)           - Panasonic audio standard
 * and the remote also drives a Panasonic TV:
 *   TV   = 128.0
 *
 * Every value can be changed from inside the app (long-press a button,
 * or Settings), because Panasonic sometimes uses another subdevice
 * (for example when the unit is switched to "REMOTE 2" mode).
 */
public final class IrCodes {

    public static final int GROUP_AMP = 0, GROUP_DVD = 1, GROUP_TV = 2;
    public static final String[] GROUP_NAMES = {"מגבר (AMP)", "DVD", "טלוויזיה (TV)"};
    public static final int[] DEFAULT_DEVICE = {160, 176, 128};
    public static final int[] DEFAULT_SUB = {0, 0, 0};

    /** -1 = no code known yet; the user can assign one with a long-press. */
    public static final int NONE = -1;

    public static final class Key {
        public final String id, label;
        public final int group, function;
        public final boolean verified, repeat;

        Key(String id, String label, int group, int function, boolean verified, boolean repeat) {
            this.id = id; this.label = label; this.group = group;
            this.function = function; this.verified = verified; this.repeat = repeat;
        }
    }

    public static final Map<String, Key> KEYS = new LinkedHashMap<>();

    private static void k(String id, String label, int group, int fn, boolean verified, boolean repeat) {
        KEYS.put(id, new Key(id, label, group, fn, verified, repeat));
    }

    static {
        // --- power & TV ---
        k("POWER",    "⏻",         GROUP_DVD, 61,  true,  false);
        k("TV_POWER", "TV ⏻",      GROUP_TV,  61,  true,  false);
        k("TV_INPUT", "INPUT AV",  GROUP_TV,  5,   true,  false);
        k("TV_VOLUP", "TV VOL +",  GROUP_TV,  32,  true,  true);
        k("TV_VOLDN", "TV VOL −",  GROUP_TV,  33,  true,  true);

        // --- sources & audio ---
        k("SUBTITLE", "SUBTITLE",  GROUP_DVD, 145, true,  false);
        k("SETUP",    "SETUP",     GROUP_DVD, 132, false, false);
        k("SRC_DVD",  "DVD",       GROUP_AMP, NONE, false, false);
        k("AUDIO",    "AUDIO",     GROUP_DVD, 51,  true,  false);
        k("SRC_USB",  "USB",       GROUP_AMP, NONE, false, false);
        k("SRC_AUX",  "AUX",       GROUP_AMP, NONE, false, false);
        k("SRC_RADIO","RADIO",     GROUP_AMP, NONE, false, false);
        k("VOLUP",    "VOL +",     GROUP_AMP, 32,  true,  true);
        k("VOLDN",    "VOL −",     GROUP_AMP, 33,  true,  true);
        k("MUTE",     "MUTE",      GROUP_AMP, 50,  true,  false);

        // --- transport ---
        k("PREV",     "⏮",         GROUP_DVD, 73,  true,  false);
        k("STOP",     "⏹",         GROUP_DVD, 0,   true,  false);
        k("NEXT",     "⏭",         GROUP_DVD, 74,  true,  false);
        k("REW",      "⏪",         GROUP_DVD, 4,   true,  true);
        k("PLAY",     "⏯",         GROUP_DVD, 10,  true,  false);
        k("FF",       "⏩",         GROUP_DVD, 5,   true,  true);
        k("PAUSE",    "⏸",         GROUP_DVD, 6,   true,  false);
        k("EJECT",    "⏏",         GROUP_DVD, 1,   true,  false);

        // --- menus & navigation ---
        k("TOPMENU",  "TOP MENU",  GROUP_DVD, 155, true,  false);
        k("MENU",     "MENU",      GROUP_DVD, 128, false, false);
        k("UP",       "▲",         GROUP_DVD, 133, false, true);
        k("DOWN",     "▼",         GROUP_DVD, 134, false, true);
        k("LEFT",     "◀",         GROUP_DVD, 135, false, true);
        k("RIGHT",    "▶",         GROUP_DVD, 136, false, true);
        k("OK",       "OK",        GROUP_DVD, 130, true,  false);
        k("OPTION",   "OPTION",    GROUP_DVD, NONE, false, false);
        k("RETURN",   "RETURN",    GROUP_DVD, 129, false, false);

        // --- sound / misc ---
        k("SOUND",    "SOUND",     GROUP_AMP, NONE, false, false);
        k("SRD",      "SRD",       GROUP_AMP, NONE, false, false);
        k("SLOW",     "SLOW",      GROUP_DVD, NONE, false, false);
        k("FRAME",    "FRAME",     GROUP_DVD, NONE, false, false);

        // --- numbers ---
        k("N1", "1", GROUP_DVD, 16, true, false);
        k("N2", "2", GROUP_DVD, 17, true, false);
        k("N3", "3", GROUP_DVD, 18, true, false);
        k("N4", "4", GROUP_DVD, 19, true, false);
        k("N5", "5", GROUP_DVD, 20, true, false);
        k("N6", "6", GROUP_DVD, 21, true, false);
        k("N7", "7", GROUP_DVD, 22, true, false);
        k("N8", "8", GROUP_DVD, 23, true, false);
        k("N9", "9", GROUP_DVD, 24, true, false);
        k("N0", "0", GROUP_DVD, 25, true, false);
        k("CANCEL", "CANCEL", GROUP_DVD, NONE, false, false);
        k("N10", "≥10", GROUP_DVD, 137, true, false);
    }

    private IrCodes() {}

    // ---------- resolved codes (defaults + user changes) ----------

    public static int groupDevice(SharedPreferences p, int g) {
        return p.getInt("g" + g + "_dev", DEFAULT_DEVICE[g]);
    }

    public static int groupSub(SharedPreferences p, int g) {
        return p.getInt("g" + g + "_sub", DEFAULT_SUB[g]);
    }

    public static void setGroup(SharedPreferences p, int g, int dev, int sub) {
        p.edit().putInt("g" + g + "_dev", dev).putInt("g" + g + "_sub", sub).apply();
    }

    /** Which group the red power button uses (theater power can live on DVD or AMP). */
    public static int powerGroup(SharedPreferences p) {
        return p.getInt("power_group", GROUP_DVD);
    }

    /** Returns {device, subdevice, function} or null when the key has no code. */
    public static int[] resolve(SharedPreferences p, Key key) {
        String custom = p.getString("key_" + key.id, null);
        if (custom != null) {
            String[] a = custom.split(",");
            if (a.length == 3) {
                try {
                    return new int[]{Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2])};
                } catch (NumberFormatException ignored) { }
            }
        }
        if (key.function == NONE) return null;
        int g = key.id.equals("POWER") ? powerGroup(p) : key.group;
        return new int[]{groupDevice(p, g), groupSub(p, g), key.function};
    }

    public static boolean isCustom(SharedPreferences p, Key key) {
        return p.contains("key_" + key.id);
    }

    public static void setCustom(SharedPreferences p, Key key, int d, int s, int f) {
        p.edit().putString("key_" + key.id, d + "," + s + "," + f).apply();
    }

    public static void clearCustom(SharedPreferences p, Key key) {
        p.edit().remove("key_" + key.id).apply();
    }
}
