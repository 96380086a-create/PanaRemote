package com.panaremote.xh105;

import android.content.SharedPreferences;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Code table for the Panasonic SC-XH105 DVD home theater (remote N2QAYB000974).
 *
 * Panasonic DVD home theaters use Panasonic device 160 with several subdevices:
 *   160.0   amplifier: volume, mute, sources
 *   160.4   tuner
 *   160.16  sound effects
 *   160.28  power, numbers, skip
 *   160.34  disc playback and on-screen menus
 * and the TV buttons use the Panasonic TV device 128.0.
 *
 * Sources: real captures of the N2QAYB000210 remote (SA-PT660) and the SA-PT series code set
 * in Flipper-IRDB, cross-checked with the Panasonic "DVD Player 160.x" and "Receiver 160.x" tables in irdb.
 */
public final class IrCodes {

    /** Confidence of the built-in code. */
    public static final int SURE = 2, LIKELY = 1, UNKNOWN = 0;

    public static final class Key {
        public final String id, label, hebrew;
        public final int[] code;       // {device, subdevice, function} or null
        public final int[][] alts;     // other candidate codes for this button
        public final int confidence;
        public final boolean repeat;

        Key(String id, String label, String hebrew, int[] code, int confidence, boolean repeat, int[][] alts) {
            this.id = id; this.label = label; this.hebrew = hebrew; this.code = code;
            this.confidence = confidence; this.repeat = repeat; this.alts = alts;
        }
    }

    public static final Map<String, Key> KEYS = new LinkedHashMap<>();

    private static int[] c(int d, int s, int f) { return new int[]{d, s, f}; }

    private static void k(String id, String label, String he, int[] code, int conf, boolean rep, int[]... alts) {
        KEYS.put(id, new Key(id, label, he, code, conf, rep, alts));
    }

    static {
        // power
        k("POWER", "⏻", "הדלקה / כיבוי", c(160, 28, 61), SURE, false);

        // sources
        k("SRC_DVD",   "DVD",   "מקור DVD/CD",   c(160, 34, 164), LIKELY, false, c(160, 0, 163), c(160, 0, 148));
        k("SRC_USB",   "USB",   "מקור USB",      c(160, 0, 155),  LIKELY, false, c(160, 28, 203), c(160, 0, 132), c(160, 28, 184));
        k("SRC_AUX",   "AUX",   "מקור AUX",      c(160, 0, 154),  SURE,   false);
        k("SRC_RADIO", "RADIO", "רדיו FM",       c(160, 4, 164),  SURE,   false);

        // volume
        k("VOLUP", "+",    "הגברת עוצמה",  c(160, 0, 32), SURE, true);
        k("VOLDN", "−",    "הנמכת עוצמה",  c(160, 0, 33), SURE, true);
        k("MUTE",  "MUTE", "השתקה",        c(160, 0, 50), SURE, false);

        // playback
        k("PREV",  "⏮", "הקודם",       c(160, 28, 73), SURE, false);
        k("NEXT",  "⏭", "הבא",         c(160, 28, 74), SURE, false);
        k("REW",   "⏪", "הרצה אחורה",  c(160, 34, 2),  SURE, false);
        k("FF",    "⏩", "הרצה קדימה",  c(160, 34, 3),  SURE, false);
        k("PLAY",  "▶",  "ניגון",       c(160, 34, 10), SURE, false, c(160, 28, 10));
        k("PAUSE", "⏸", "השהיה",       c(160, 34, 6),  SURE, false);
        k("STOP",  "⏹", "עצירה",       c(160, 34, 0),  SURE, false);

        // menus & navigation
        k("TOPMENU", "TOP MENU", "תפריט ראשי", c(160, 34, 171), SURE, false, c(160, 28, 171));
        k("MENU",    "MENU",     "תפריט",      c(160, 34, 192), SURE, false);
        k("UP",      "▲",  "למעלה",  c(160, 34, 52), SURE, true);
        k("DOWN",    "▼",  "למטה",   c(160, 34, 53), SURE, true);
        k("LEFT",    "◀",  "שמאלה",  c(160, 34, 55), SURE, true);
        k("RIGHT",   "▶",  "ימינה",  c(160, 34, 54), SURE, true);
        k("OK",      "OK", "אישור",  c(160, 34, 198), SURE, false);
        k("RETURN",  "↩",  "חזרה",   c(160, 34, 196), SURE, false);
        k("OPTION",  "OPTION", "אפשרויות", c(160, 34, 87), LIKELY, false, c(160, 34, 142));

        // disc & sound
        k("SUBTITLE", "SUBTITLE", "כתוביות",      c(160, 34, 174), SURE, false);
        k("AUDIO",    "AUDIO",    "שפת שמע",     c(160, 34, 51),  SURE, false);
        k("SETUP",    "SETUP",    "הגדרות מערכת", c(160, 34, 181), SURE, false);
        k("SOUND",    "SOUND",    "אפקט צליל",    c(160, 16, 131), SURE, false, c(160, 20, 176));
        k("SRD",      "SRD",      "סראונד",       c(160, 0, 196),  LIKELY, false, c(160, 18, 177), c(160, 18, 48), c(160, 0, 180));
        k("SLOW",     "SLOW",     "הילוך איטי",   null, UNKNOWN, false, c(160, 34, 3), c(160, 34, 2));
        k("FRAME",    "FRAME",    "פריים בודד",   null, UNKNOWN, false);

        // numbers
        String[] he = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9"};
        for (int n = 1; n <= 9; n++) k("N" + n, String.valueOf(n), he[n], c(160, 28, 15 + n), SURE, false);
        k("N0",     "0",      "0",       c(160, 28, 25),  SURE, false);
        k("N10",    "≥10",    "10 ומעלה", c(160, 28, 132), SURE, false);
        k("CANCEL", "CANCEL", "ביטול",   c(160, 34, 128), SURE, false);

        // TV (Panasonic TV device 128.0)
        k("TV_POWER", "TV ⏻",  "הדלקת טלוויזיה", c(128, 0, 61), SURE, false);
        k("TV_INPUT", "INPUT", "כניסת AV",      c(128, 0, 5),  SURE, false);
        k("TV_VOLUP", "+",     "עוצמת TV +",    c(128, 0, 32), SURE, true);
        k("TV_VOLDN", "−",     "עוצמת TV −",    c(128, 0, 33), SURE, true);
    }

    private IrCodes() {}

    /** Returns {device, subdevice, function} (user's choice first), or null when unknown. */
    public static int[] resolve(SharedPreferences p, Key key) {
        String custom = p.getString("code_" + key.id, null);
        if (custom != null) {
            int[] v = parse(custom);
            if (v != null) return v;
        }
        return key.code;
    }

    public static boolean isCustom(SharedPreferences p, Key key) {
        return p.contains("code_" + key.id);
    }

    public static void setCustom(SharedPreferences p, Key key, int[] code) {
        p.edit().putString("code_" + key.id, format(code)).apply();
    }

    public static void clearCustom(SharedPreferences p, Key key) {
        p.edit().remove("code_" + key.id).apply();
    }

    public static String format(int[] code) {
        return code == null ? "—" : code[0] + "." + code[1] + ":" + code[2];
    }

    /** Parses "160.34:198" (also accepts commas or spaces). */
    public static int[] parse(String s) {
        String[] a = s.trim().split("[^0-9]+");
        if (a.length != 3) return null;
        try {
            int[] v = {Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2])};
            for (int x : v) if (x < 0 || x > 255) return null;
            return v;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
