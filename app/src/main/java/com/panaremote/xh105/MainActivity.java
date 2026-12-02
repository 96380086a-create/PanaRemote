package com.panaremote.xh105;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import android.os.Build;
import android.widget.CheckBox;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {

    // palette
    private static final int BG = Color.parseColor("#0E1116");
    private static final int CARD = Color.parseColor("#161B22");
    private static final int KEY = Color.parseColor("#222A34");
    private static final int KEY_DOWN = Color.parseColor("#34404E");
    private static final int ACCENT = Color.parseColor("#3D7BFF");
    private static final int ACCENT_DOWN = Color.parseColor("#2A5BC4");
    private static final int POWER = Color.parseColor("#E5484D");
    private static final int POWER_DOWN = Color.parseColor("#B8363A");
    private static final int TEXT = Color.parseColor("#E8EDF2");
    private static final int MUTED = Color.parseColor("#8B98A5");
    private static final int AMBER = Color.parseColor("#F5A524");
    private static final int LED_OFF = Color.parseColor("#2A1416");
    private static final int LED_ON = Color.parseColor("#FF3B3B");

    private static final int S_NORMAL = 0, S_ACCENT = 1, S_POWER = 2, S_FLAT = 3;

    private ConsumerIrManager ir;
    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable repeater, autoScan;
    private boolean editMode;

    private View led;
    private TextView status, editBanner;
    private final List<TextView> tabs = new ArrayList<>();
    private final List<View> pages = new ArrayList<>();
    private final Map<String, View> dots = new HashMap<>();
    private final Map<String, TextView> keyViews = new HashMap<>();

    // ================================================================ lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("remote", MODE_PRIVATE);
        ir = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        applyKeepScreenOn();
        setContentView(buildUi());
        selectTab(prefs.getInt("tab", 0));

        if (ir == null || !ir.hasIrEmitter()) {
            new AlertDialog.Builder(this)
                    .setTitle("לא נמצא משדר אינפרא-אדום")
                    .setMessage("הטלפון לא מדווח על משדר IR, ולכן לא ניתן לשלוח פקודות.")
                    .setPositiveButton("הבנתי", null)
                    .show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopRepeat();
        stopAutoScan();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ================================================================ layout

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        root.addView(buildHeader());
        root.addView(buildTabs());

        editBanner = new TextView(this);
        editBanner.setText("מצב עריכה: הקש על כפתור כדי לבחור את הקוד שלו  ·  הקש כאן לסיום");
        editBanner.setTextColor(Color.BLACK);
        editBanner.setTextSize(13);
        editBanner.setGravity(Gravity.CENTER);
        editBanner.setPadding(dp(12), dp(8), dp(12), dp(8));
        editBanner.setBackgroundColor(AMBER);
        editBanner.setVisibility(View.GONE);
        editBanner.setOnClickListener(v -> setEditMode(false));
        root.addView(editBanner);

        FrameLayout pager = new FrameLayout(this);
        pages.add(scroll(buildMainPage()));
        pages.add(scroll(buildNumbersPage()));
        pages.add(scroll(buildTvPage()));
        for (View p : pages) pager.addView(p);
        root.addView(pager, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        status = new TextView(this);
        status.setTextColor(MUTED);
        status.setTextSize(12);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(8), dp(6), dp(8), dp(10));
        status.setText("נקודה כתומה על כפתור = קוד שעדיין לא אומת בדגם שלך");
        root.addView(status);

        refreshKeys();
        return root;
    }

    private View buildHeader() {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(18), dp(14), dp(8), dp(6));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView t = text("Panasonic", 20, TEXT, true);
        TextView st = text("SC-XH105 · שלט אינפרא-אדום", 13, MUTED, false);
        titles.addView(t);
        titles.addView(st);
        h.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        led = new View(this);
        led.setBackground(oval(LED_OFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(12), dp(12));
        lp.setMargins(dp(8), 0, dp(8), 0);
        h.addView(led, lp);

        TextView menu = text("⋮", 26, TEXT, true);
        menu.setPadding(dp(14), dp(2), dp(14), dp(6));
        menu.setOnClickListener(v -> showMenu());
        h.addView(menu);
        return h;
    }

    private View buildTabs() {
        LinearLayout bar = new LinearLayout(this);
        bar.setPadding(dp(14), dp(6), dp(14), dp(8));
        String[] names = {"שלט", "מספרים ושמע", "טלוויזיה"};
        LinearLayout seg = new LinearLayout(this);
        seg.setBackground(round(CARD, 14));
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView tab = text(names[i], 14, MUTED, true);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(0, dp(9), 0, dp(9));
            tab.setOnClickListener(v -> selectTab(idx));
            tabs.add(tab);
            seg.addView(tab, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        bar.addView(seg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return bar;
    }

    private void selectTab(int idx) {
        if (idx < 0 || idx >= pages.size()) idx = 0;
        for (int i = 0; i < pages.size(); i++) {
            boolean on = i == idx;
            pages.get(i).setVisibility(on ? View.VISIBLE : View.GONE);
            tabs.get(i).setTextColor(on ? Color.WHITE : MUTED);
            tabs.get(i).setBackground(on ? round(KEY_DOWN, 11) : null);
        }
        prefs.edit().putInt("tab", idx).apply();
    }

    private ScrollView scroll(View content) {
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.addView(content);
        return s;
    }

    private LinearLayout page() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(14), dp(2), dp(14), dp(14));
        p.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        return p;
    }

    // ---------------------------------------------------------------- page 1: main remote

    private View buildMainPage() {
        LinearLayout p = page();

        // power
        LinearLayout powerRow = new LinearLayout(this);
        powerRow.setGravity(Gravity.CENTER);
        powerRow.setPadding(0, dp(6), 0, dp(10));
        View power = key("POWER", S_POWER, 30);
        powerRow.addView(power, new LinearLayout.LayoutParams(dp(84), dp(84)));
        p.addView(powerRow);

        // sources
        LinearLayout src = card("מקור");
        src.addView(row(52, key("SRC_DVD", S_FLAT, 15), key("SRC_USB", S_FLAT, 15),
                key("SRC_AUX", S_FLAT, 15), key("SRC_RADIO", S_FLAT, 15)));
        p.addView(src);

        // volume
        LinearLayout vol = card("עוצמה");
        vol.addView(row(64, key("VOLDN", S_NORMAL, 30), key("MUTE", S_NORMAL, 15), key("VOLUP", S_NORMAL, 30)));
        p.addView(vol);

        // playback
        LinearLayout play = card("ניגון");
        play.addView(row(56, key("PREV", S_NORMAL, 20), key("REW", S_NORMAL, 20),
                key("PLAY", S_ACCENT, 22), key("FF", S_NORMAL, 20), key("NEXT", S_NORMAL, 20)));
        play.addView(row(48, key("STOP", S_NORMAL, 18), key("PAUSE", S_NORMAL, 18)));
        p.addView(play);

        // navigation
        LinearLayout nav = card("תפריטים וניווט");
        nav.addView(row(46, key("TOPMENU", S_FLAT, 13), key("MENU", S_FLAT, 13)));
        nav.addView(buildDpad());
        nav.addView(row(46, key("RETURN", S_FLAT, 20), key("OPTION", S_FLAT, 13)));
        p.addView(nav);
        return p;
    }

    private View buildDpad() {
        int size = dp(236);
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(0, dp(8), 0, dp(8));

        LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        pad.setBackground(oval(KEY));
        pad.setPadding(dp(8), dp(8), dp(8), dp(8));

        pad.addView(row(0, spacer(), key("UP", S_FLAT, 22), spacer()), weightRow());
        pad.addView(row(0, key("LEFT", S_FLAT, 22), key("OK", S_ACCENT, 18), key("RIGHT", S_FLAT, 22)), weightRow());
        pad.addView(row(0, spacer(), key("DOWN", S_FLAT, 22), spacer()), weightRow());

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.CENTER_HORIZONTAL);
        wrap.addView(pad, lp);
        return wrap;
    }

    private LinearLayout.LayoutParams weightRow() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
    }

    // ---------------------------------------------------------------- page 2: numbers & audio

    private View buildNumbersPage() {
        LinearLayout p = page();

        LinearLayout nums = card("מספרים");
        nums.addView(row(58, key("N1", S_NORMAL, 22), key("N2", S_NORMAL, 22), key("N3", S_NORMAL, 22)));
        nums.addView(row(58, key("N4", S_NORMAL, 22), key("N5", S_NORMAL, 22), key("N6", S_NORMAL, 22)));
        nums.addView(row(58, key("N7", S_NORMAL, 22), key("N8", S_NORMAL, 22), key("N9", S_NORMAL, 22)));
        nums.addView(row(58, key("CANCEL", S_FLAT, 13), key("N0", S_NORMAL, 22), key("N10", S_FLAT, 18)));
        p.addView(nums);

        LinearLayout disc = card("דיסק");
        disc.addView(row(50, key("SUBTITLE", S_FLAT, 13), key("AUDIO", S_FLAT, 13), key("SETUP", S_FLAT, 13)));
        disc.addView(row(50, key("SLOW", S_FLAT, 13), key("FRAME", S_FLAT, 13)));
        p.addView(disc);

        LinearLayout snd = card("צליל");
        snd.addView(row(50, key("SOUND", S_FLAT, 13), key("SRD", S_FLAT, 13)));
        p.addView(snd);
        return p;
    }

    // ---------------------------------------------------------------- page 3: TV

    private View buildTvPage() {
        LinearLayout p = page();
        LinearLayout tv = card("טלוויזיה Panasonic");
        tv.addView(row(64, key("TV_POWER", S_POWER, 16), key("TV_INPUT", S_FLAT, 14)));
        tv.addView(row(64, key("TV_VOLDN", S_NORMAL, 30), key("TV_VOLUP", S_NORMAL, 30)));
        p.addView(tv);

        TextView note = text("הכפתורים האלה שולטים בטלוויזיה של Panasonic, כמו בשלט המקורי.", 13, MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(8), dp(12), dp(8), 0);
        p.addView(note);
        return p;
    }

    // ---------------------------------------------------------------- building blocks

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable oval(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(CARD, 22));
        c.setPadding(dp(10), dp(10), dp(10), dp(10));
        TextView t = text(title, 13, MUTED, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, 0, 0, dp(4));
        c.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    private View spacer() {
        return new View(this);
    }

    /** A row of equally wide views; heightDp 0 = fill parent height. */
    private LinearLayout row(int heightDp, View... views) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (View v : views) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    heightDp == 0 ? ViewGroup.LayoutParams.MATCH_PARENT : dp(heightDp), 1);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            r.addView(v, lp);
        }
        return r;
    }

    private View key(final String id, final int style, float textSize) {
        final IrCodes.Key k = IrCodes.KEYS.get(id);
        FrameLayout box = new FrameLayout(this);

        TextView b = text(k.label, textSize, TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setContentDescription(k.hebrew);
        b.setBackground(keyBackground(style));
        box.addView(b, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        keyViews.put(id, b);

        View dot = new View(this);
        dot.setBackground(oval(AMBER));
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(7), dp(7), Gravity.TOP | Gravity.RIGHT);
        dlp.setMargins(0, dp(7), dp(9), 0);
        box.addView(dot, dlp);
        dots.put(id, dot);

        b.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setPressed(true);
                    if (!editMode) {
                        if (prefs.getBoolean("haptic", true)) v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        press(k);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    v.setPressed(false);
                    stopRepeat();
                    if (editMode) showKeyEditor(k);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    stopRepeat();
                    return true;
            }
            return false;
        });
        return box;
    }

    private StateListDrawable keyBackground(int style) {
        int up, down;
        switch (style) {
            case S_ACCENT: up = ACCENT; down = ACCENT_DOWN; break;
            case S_POWER: up = POWER; down = POWER_DOWN; break;
            case S_FLAT: up = Color.parseColor("#1C232C"); down = KEY_DOWN; break;
            default: up = KEY; down = KEY_DOWN;
        }
        float r = style == S_POWER ? 60 : 16;
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, round(down, r));
        s.addState(new int[]{}, round(up, r));
        return s;
    }

    private void refreshKeys() {
        for (Map.Entry<String, View> e : dots.entrySet()) {
            IrCodes.Key k = IrCodes.KEYS.get(e.getKey());
            boolean custom = IrCodes.isCustom(prefs, k);
            int[] code = IrCodes.resolve(prefs, k);
            boolean warn = !custom && k.confidence != IrCodes.SURE;
            e.getValue().setVisibility(warn ? View.VISIBLE : View.GONE);
            keyViews.get(e.getKey()).setAlpha(code == null ? 0.45f : 1f);
        }
    }

    // ================================================================ sending

    private void press(final IrCodes.Key k) {
        final int[] c = IrCodes.resolve(prefs, k);
        if (c == null) {
            status.setText(k.hebrew + ": עדיין אין קוד. בתפריט ⋮ בחר \"עריכת קודים\".");
            return;
        }
        send(c, k.hebrew);
        if (k.repeat) {
            repeater = new Runnable() {
                @Override public void run() {
                    send(c, null, 1);
                    handler.postDelayed(this, 140);
                }
            };
            handler.postDelayed(repeater, 500);
        }
    }

    private void stopRepeat() {
        if (repeater != null) handler.removeCallbacks(repeater);
        repeater = null;
    }

    private final Runnable ledOff = () -> led.setBackground(oval(LED_OFF));
    private final ExecutorService irThread = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean(false);

    /** Frames per press (a real remote repeats the frame while the key is held). */
    private int frames() {
        return prefs.getInt("frames", 3);
    }

    /** Carrier actually used: the chosen one, moved inside the ranges the phone reports. */
    private int carrier() {
        int want = prefs.getInt("carrier", PanasonicIr.CARRIER_HZ);
        if (ir == null) return want;
        try {
            ConsumerIrManager.CarrierFrequencyRange[] ranges = ir.getCarrierFrequencies();
            if (ranges == null || ranges.length == 0) return want;
            int best = want, bestDist = Integer.MAX_VALUE;
            for (ConsumerIrManager.CarrierFrequencyRange r : ranges) {
                int v = Math.max(r.getMinFrequency(), Math.min(r.getMaxFrequency(), want));
                int dist = Math.abs(v - want);
                if (dist < bestDist) { best = v; bestDist = dist; }
            }
            return best;
        } catch (Exception e) {
            return want;
        }
    }

    private void send(int[] c, String label) {
        send(c, label, frames());
    }

    private void send(final int[] c, String label, final int nFrames) {
        if (label != null) status.setText(label + "   ·   " + IrCodes.format(c));
        led.setBackground(oval(LED_ON));
        handler.removeCallbacks(ledOff);
        handler.postDelayed(ledOff, 160);
        if (ir == null || !ir.hasIrEmitter()) return;
        if (!busy.compareAndSet(false, true)) return;   // previous transmission still running
        final int hz = carrier();
        final boolean cycles = prefs.getBoolean("cycles", false);
        irThread.execute(() -> {
            try {
                int[] p = PanasonicIr.pattern(c[0], c[1], c[2], nFrames);
                if (cycles) p = PanasonicIr.toCycles(p, hz);
                ir.transmit(hz, p);
            } catch (final Exception ex) {
                handler.post(() -> new AlertDialog.Builder(this)
                        .setTitle("שגיאה בשליחה")
                        .setMessage(String.valueOf(ex))
                        .setPositiveButton("סגור", null)
                        .show());
            } finally {
                busy.set(false);
            }
        });
    }

    // ================================================================ menu

    private void showMenu() {
        String[] items = {
                "אבחון ובדיקת שידור",
                editMode ? "סיום עריכת קודים" : "עריכת קודים לכפתורים",
                "מאתר קודים (סריקה)",
                "הגדרות שידור",
                "על הקודים"
        };
        new AlertDialog.Builder(this)
                .setItems(items, (d, which) -> {
                    if (which == 0) showDiagnostics();
                    else if (which == 1) setEditMode(!editMode);
                    else if (which == 2) showFinder(null);
                    else if (which == 3) showSettings();
                    else showAbout();
                })
                .show();
    }

    private void setEditMode(boolean on) {
        editMode = on;
        editBanner.setVisibility(on ? View.VISIBLE : View.GONE);
    }

    private void showDiagnostics() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), 0);

        StringBuilder sb = new StringBuilder();
        sb.append("טלפון: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                .append(" · Android ").append(Build.VERSION.RELEASE).append('\n');
        boolean has = ir != null && ir.hasIrEmitter();
        sb.append("משדר IR: ").append(has ? "קיים" : "לא נמצא").append('\n');
        if (has) {
            try {
                ConsumerIrManager.CarrierFrequencyRange[] r = ir.getCarrierFrequencies();
                sb.append("תדרים נתמכים: ");
                if (r == null || r.length == 0) sb.append("לא דווח");
                else for (ConsumerIrManager.CarrierFrequencyRange x : r)
                    sb.append(x.getMinFrequency()).append("–").append(x.getMaxFrequency()).append(" Hz  ");
                sb.append('\n');
            } catch (Exception e) {
                sb.append("תדרים נתמכים: שגיאה (").append(e.getMessage()).append(")\n");
            }
        }
        sb.append("משדר כעת: ").append(carrier()).append(" Hz, ").append(frames()).append(" פעמים לכל לחיצה")
                .append(prefs.getBoolean("cycles", false) ? ", ביחידות מחזורים" : "").append("\n\n");
        sb.append("כוון את הקצה העליון של הטלפון (שם המשדר) ישר אל חלון החיישן של המערכת, ממרחק של 1–3 מטרים.");
        TextView info = text(sb.toString(), 14, Color.parseColor("#C9D3DC"), false);
        box.addView(info);

        box.addView(sectionTitle("בדיקות"));
        Object[][] tests = {
                {"הדלקה / כיבוי של המערכת", new int[]{160, 28, 61}},
                {"השתקה של המערכת", new int[]{160, 0, 50}},
                {"הגברת עוצמה", new int[]{160, 0, 32}},
                {"הדלקת טלוויזיה Panasonic", new int[]{128, 0, 61}},
        };
        for (Object[] t : tests) {
            final int[] code = (int[]) t[1];
            TextView b = chip(t[0] + "   " + IrCodes.format(code));
            b.setTextSize(14);
            b.setOnClickListener(v -> send(code, (String) t[0]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            lp.topMargin = dp(6);
            box.addView(b, lp);
        }

        final TextView cam = chip("שידור רציף 5 שניות (לבדיקה במצלמה)");
        cam.setTextSize(14);
        cam.setOnClickListener(v -> {
            final long end = System.currentTimeMillis() + 5000;
            handler.post(new Runnable() {
                @Override public void run() {
                    send(new int[]{0, 0, 255}, "בדיקת מצלמה", 2);
                    if (System.currentTimeMillis() < end) handler.postDelayed(this, 300);
                }
            });
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        lp.topMargin = dp(6);
        box.addView(cam, lp);
        TextView camHelp = text("בזמן השידור כוון מצלמה של טלפון אחר אל הקצה העליון של הטלפון הזה. נקודת אור סגולה מהבהבת = המשדר עובד.",
                12, MUTED, false);
        camHelp.setPadding(0, dp(6), 0, 0);
        box.addView(camHelp);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        new AlertDialog.Builder(this)
                .setTitle("אבחון ובדיקת שידור")
                .setView(sv)
                .setPositiveButton("סגור", null)
                .setNeutralButton("הגדרות שידור", (d, w) -> showSettings())
                .show();
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("על הקודים")
                .setMessage("פרוטוקול Panasonic (Kaseikyo), 37kHz.\n\n"
                        + "מערכת הקולנוע: מכשיר 160\n"
                        + "  160.0  עוצמה, השתקה ומקורות\n"
                        + "  160.4  רדיו\n"
                        + "  160.16 צליל\n"
                        + "  160.28 הדלקה, מספרים ודילוג\n"
                        + "  160.34 ניגון ותפריטים\n"
                        + "טלוויזיה: 128.0\n\n"
                        + "נקודה כתומה = קוד שלא אומת בדגם הזה. אפשר לנסות קודים חלופיים במצב עריכה.")
                .setPositiveButton("סגור", null)
                .show();
    }

    // ================================================================ key editor

    private void showKeyEditor(final IrCodes.Key k) {
        int[] cur = IrCodes.resolve(prefs, k);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        String conf = IrCodes.isCustom(prefs, k) ? "קוד שבחרת בעצמך"
                : k.confidence == IrCodes.SURE ? "קוד מאומת"
                : k.confidence == IrCodes.LIKELY ? "קוד סביר, לא אומת בדגם הזה"
                : "אין קוד ידוע";
        TextView info = new TextView(this);
        info.setText(conf);
        box.addView(info);

        final EditText field = new EditText(this);
        field.setHint("160.34:198");
        field.setInputType(InputType.TYPE_CLASS_PHONE);
        field.setGravity(Gravity.CENTER);
        field.setTextSize(20);
        if (cur != null) field.setText(IrCodes.format(cur));
        box.addView(field);

        List<int[]> candidates = new ArrayList<>();
        if (k.code != null) candidates.add(k.code);
        for (int[] a : k.alts) candidates.add(a);
        if (!candidates.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("קודים אפשריים (הקשה שולחת וממלאת):");
            t.setPadding(0, dp(10), 0, dp(4));
            box.addView(t);
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.VERTICAL);
            for (final int[] cand : candidates) {
                TextView chip = text(IrCodes.format(cand) + (cand == k.code ? "   (ברירת מחדל)" : ""), 15, TEXT, false);
                chip.setGravity(Gravity.CENTER);
                chip.setPadding(dp(10), dp(10), dp(10), dp(10));
                chip.setBackground(round(KEY, 12));
                chip.setOnClickListener(v -> {
                    field.setText(IrCodes.format(cand));
                    send(cand, "בדיקה");
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(6);
                chips.addView(chip, lp);
            }
            box.addView(chips);
        }

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(k.hebrew + "  (" + k.label + ")")
                .setView(box)
                .setPositiveButton("שמור", null)
                .setNeutralButton("נסה", null)
                .setNegativeButton("ברירת מחדל", (d, w) -> {
                    IrCodes.clearCustom(prefs, k);
                    refreshKeys();
                })
                .create();
        dlg.setOnShowListener(x -> {
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                int[] c = IrCodes.parse(field.getText().toString());
                if (c == null) toast("כתוב קוד בצורה 160.34:198");
                else send(c, "בדיקה");
            });
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int[] c = IrCodes.parse(field.getText().toString());
                if (c == null) { toast("כתוב קוד בצורה 160.34:198"); return; }
                IrCodes.setCustom(prefs, k, c);
                refreshKeys();
                toast("נשמר");
                dlg.dismiss();
            });
        });
        dlg.show();
    }

    // ================================================================ code finder

    private void stopAutoScan() {
        if (autoScan != null) handler.removeCallbacks(autoScan);
        autoScan = null;
    }

    // history of codes sent by the finder, newest last
    private final List<int[]> finderHistory = new ArrayList<>();

    private static final String[] PRESET_NAMES = {
            "חיפוש הדלקה/כיבוי  (160.?:61)",
            "חיפוש הגברת עוצמה  (160.?:32)",
            "סריקת פקודות 160.34",
            "סריקת פקודות 160.0",
            "סריקת פקודות 160.28",
            "סריקת פקודות 160.16",
            "סריקת פקודות 160.4",
    };
    // {device, subdevice, function, which part to step: 1 = subdevice, 2 = function}
    private static final int[][] PRESETS = {
            {160, 0, 61, 1},
            {160, 0, 32, 1},
            {160, 34, 0, 2},
            {160, 0, 0, 2},
            {160, 28, 0, 2},
            {160, 16, 0, 2},
            {160, 4, 0, 2},
    };

    private void showFinder(int[] start) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(4), dp(18), 0);

        TextView help = text("1. בחר סריקה.  2. כוון את הטלפון למערכת ולחץ ▶ (אוטומטי).\n"
                + "3. ברגע שהמערכת מגיבה – לחץ על \"הגיב!\". תופיע רשימת הקודים האחרונים: שלח כל אחד שוב כדי לגלות מי בדיוק עובד, ושמור אותו לכפתור.",
                13, Color.parseColor("#C9D3DC"), false);
        box.addView(help);

        final int[] cur = start != null ? start.clone() : new int[]{160, 34, 0};
        final int[] stepPart = {2};
        final int[] speed = {1500};

        final TextView presetBtn = chip(PRESET_NAMES[2]);
        presetBtn.setTextSize(14);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        plp.topMargin = dp(10);
        box.addView(presetBtn, plp);

        final TextView big = text(IrCodes.format(cur), 34, Color.WHITE, true);
        big.setGravity(Gravity.CENTER);
        big.setPadding(0, dp(10), 0, dp(2));
        box.addView(big);
        final TextView sub = text("", 12, MUTED, false);
        sub.setGravity(Gravity.CENTER);
        box.addView(sub);

        final Runnable showCur = () -> {
            big.setText(IrCodes.format(cur));
            sub.setText(stepPart[0] == 1 ? "סורק תת-מכשיר (המספר האמצעי)" : "סורק פקודה (המספר האחרון)");
        };
        showCur.run();

        presetBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setItems(PRESET_NAMES, (d, w) -> {
                    stopAutoScan();
                    cur[0] = PRESETS[w][0]; cur[1] = PRESETS[w][1]; cur[2] = PRESETS[w][2];
                    stepPart[0] = PRESETS[w][3];
                    presetBtn.setText(PRESET_NAMES[w]);
                    showCur.run();
                }).show());

        // speed
        final int[] spOut = new int[1];
        box.addView(sectionTitle("מהירות סריקה אוטומטית"));
        RadioGroup sp = radioRow(new String[]{"מהיר", "רגיל", "איטי"}, new int[]{800, 1500, 2500}, 1500, spOut);
        for (int i = 0; i < sp.getChildCount(); i++) {
            final int val = new int[]{800, 1500, 2500}[i];
            sp.getChildAt(i).setOnClickListener(x -> speed[0] = val);
        }
        box.addView(sp);

        final Runnable fire = () -> {
            int[] c = cur.clone();
            finderHistory.add(c);
            if (finderHistory.size() > 40) finderHistory.remove(0);
            send(c, "סורק");
            showCur.run();
        };
        final Runnable stepFwd = () -> {
            cur[stepPart[0]] = (cur[stepPart[0]] + 1) % 256;
            fire.run();
        };

        LinearLayout nav = new LinearLayout(this);
        nav.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        final TextView prev = chip("◀"), once = chip("שלח"), auto = chip("▶ אוטו"), next = chip("▶|");
        for (TextView b : new TextView[]{prev, once, auto, next}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(50), 1);
            lp.setMargins(dp(3), dp(10), dp(3), 0);
            nav.addView(b, lp);
        }
        box.addView(nav);

        prev.setOnClickListener(v -> {
            stopAutoScan(); auto.setText("▶ אוטו");
            cur[stepPart[0]] = (cur[stepPart[0]] + 255) % 256;
            fire.run();
        });
        once.setOnClickListener(v -> fire.run());
        next.setOnClickListener(v -> { stopAutoScan(); auto.setText("▶ אוטו"); stepFwd.run(); });
        auto.setOnClickListener(v -> {
            if (autoScan != null) { stopAutoScan(); auto.setText("▶ אוטו"); return; }
            auto.setText("⏸ עצור");
            autoScan = new Runnable() {
                @Override public void run() {
                    stepFwd.run();
                    handler.postDelayed(this, speed[0]);
                }
            };
            handler.post(autoScan);
        });

        final TextView hit = text("הגיב!", 22, Color.WHITE, true);
        hit.setGravity(Gravity.CENTER);
        hit.setBackground(keyBackground(S_POWER));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64));
        hlp.topMargin = dp(12);
        box.addView(hit, hlp);
        hit.setOnClickListener(v -> {
            stopAutoScan();
            auto.setText("▶ אוטו");
            showRecent();
        });

        TextView found = chip("קודים שמצאתי עד עכשיו");
        found.setTextSize(14);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        flp.topMargin = dp(8);
        box.addView(found, flp);
        found.setOnClickListener(v -> showFound());

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("מאתר קודים")
                .setView(sv)
                .setNegativeButton("סגור", null)
                .create();
        dlg.setOnDismissListener(x -> stopAutoScan());
        dlg.show();
    }

    /** After "responded!": the last codes sent, newest first, each can be resent and saved. */
    private void showRecent() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(4), dp(18), 0);
        box.addView(text("המערכת מגיבה בעיכוב קטן, לכן הקוד הנכון הוא אחד האחרונים. שלח כל אחד שוב וראה מי עושה את הפעולה:",
                13, Color.parseColor("#C9D3DC"), false));
        int n = finderHistory.size();
        for (int i = n - 1; i >= Math.max(0, n - 6); i--) {
            final int[] c = finderHistory.get(i);
            LinearLayout r = new LinearLayout(this);
            r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            TextView code = text(IrCodes.format(c), 18, Color.WHITE, true);
            code.setGravity(Gravity.CENTER_VERTICAL);
            TextView again = chip("שלח");
            TextView save = chip("זה עובד ✓");
            again.setOnClickListener(v -> send(c, "בדיקה"));
            save.setOnClickListener(v -> { rememberFound(c); chooseKeyAndSave(c); });
            r.addView(code, new LinearLayout.LayoutParams(0, dp(48), 1.3f));
            LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, dp(44), 1);
            a.setMargins(dp(4), dp(4), dp(4), dp(4));
            r.addView(again, a);
            LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, dp(44), 1.2f);
            b.setMargins(dp(4), dp(4), dp(4), dp(4));
            r.addView(save, b);
            box.addView(r);
        }
        if (n == 0) box.addView(text("עוד לא נשלחו קודים.", 14, MUTED, false));
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        new AlertDialog.Builder(this)
                .setTitle("איזה קוד עבד?")
                .setView(sv)
                .setPositiveButton("סגור", null)
                .show();
    }

    private void rememberFound(int[] c) {
        String list = prefs.getString("found", "");
        String item = IrCodes.format(c);
        if (!(" " + list + " ").contains(" " + item + " ")) list = (list + " " + item).trim();
        prefs.edit().putString("found", list).apply();
    }

    private void showFound() {
        String list = prefs.getString("found", "").trim();
        new AlertDialog.Builder(this)
                .setTitle("קודים שמצאתי")
                .setMessage(list.isEmpty() ? "עדיין אין. כשתמצא קוד שעובד, לחץ עליו \"זה עובד ✓\"." : list.replace(" ", "\n")
                        + "\n\nאפשר לשלוח לי את הרשימה הזו כדי שאעדכן את ברירות המחדל.")
                .setPositiveButton("סגור", null)
                .show();
    }

    private TextView chip(String s) {
        TextView t = text(s, 16, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(KEY, 12));
        return t;
    }

    private void chooseKeyAndSave(final int[] code) {
        final List<IrCodes.Key> list = new ArrayList<>(IrCodes.KEYS.values());
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = list.get(i).hebrew + "  (" + list.get(i).label + ")";
        new AlertDialog.Builder(this)
                .setTitle("לשמור " + IrCodes.format(code) + " לכפתור:")
                .setItems(names, (d, which) -> {
                    IrCodes.setCustom(prefs, list.get(which), code);
                    refreshKeys();
                    toast("נשמר לכפתור " + list.get(which).hebrew);
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    // ================================================================ settings

    private void applyKeepScreenOn() {
        if (prefs.getBoolean("keep_on", false)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private RadioGroup radioRow(String[] labels, int[] values, int current, final int[] out) {
        RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.HORIZONTAL);
        for (int i = 0; i < labels.length; i++) {
            final int v = values[i];
            RadioButton rb = new RadioButton(this);
            rb.setText(labels[i]);
            rb.setId(View.generateViewId());
            rb.setOnClickListener(x -> out[0] = v);
            rg.addView(rb);
            if (v == current) rg.check(rb.getId());
        }
        out[0] = current;
        return rg;
    }

    private TextView sectionTitle(String s) {
        TextView t = text(s, 14, Color.parseColor("#9AA7B4"), true);
        t.setPadding(0, dp(12), 0, dp(2));
        return t;
    }

    private void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), 0);

        final int[] frames = new int[1], carrier = new int[1];
        box.addView(sectionTitle("כמה פעמים לשדר כל לחיצה"));
        box.addView(radioRow(new String[]{"1", "2", "3", "5"}, new int[]{1, 2, 3, 5}, frames(), frames));
        box.addView(sectionTitle("תדר גל נושא"));
        box.addView(radioRow(new String[]{"36k", "37k", "38k", "40k"}, new int[]{36000, 37000, 38000, 40000},
                prefs.getInt("carrier", PanasonicIr.CARRIER_HZ), carrier));

        final CheckBox cycles = new CheckBox(this);
        cycles.setText("שידור ביחידות מחזורים (רק אם שום דבר אחר לא עוזר)");
        cycles.setChecked(prefs.getBoolean("cycles", false));
        final CheckBox haptic = new CheckBox(this);
        haptic.setText("רטט בלחיצה");
        haptic.setChecked(prefs.getBoolean("haptic", true));
        final CheckBox keepOn = new CheckBox(this);
        keepOn.setText("מסך דולק כל עוד האפליקציה פתוחה");
        keepOn.setChecked(prefs.getBoolean("keep_on", false));
        box.addView(sectionTitle("עוד"));
        box.addView(cycles);
        box.addView(haptic);
        box.addView(keepOn);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        new AlertDialog.Builder(this)
                .setTitle("הגדרות שידור")
                .setView(sv)
                .setPositiveButton("שמור", (d, w) -> {
                    prefs.edit()
                            .putInt("frames", frames[0])
                            .putInt("carrier", carrier[0])
                            .putBoolean("cycles", cycles.isChecked())
                            .putBoolean("haptic", haptic.isChecked())
                            .putBoolean("keep_on", keepOn.isChecked())
                            .apply();
                    applyKeepScreenOn();
                })
                .setNeutralButton("איפוס קודים", (d, w) -> new AlertDialog.Builder(this)
                        .setMessage("למחוק את כל הקודים שבחרת ולחזור לברירת המחדל?")
                        .setPositiveButton("כן", (a, b) -> {
                            SharedPreferences.Editor e = prefs.edit();
                            for (IrCodes.Key k : IrCodes.KEYS.values()) e.remove("code_" + k.id);
                            e.apply();
                            refreshKeys();
                        })
                        .setNegativeButton("לא", null)
                        .show())
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
