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
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int BG = Color.parseColor("#121417");
    private static final int BODY = Color.parseColor("#1E2226");
    private static final int KEY = Color.parseColor("#2C3238");
    private static final int KEY_PRESSED = Color.parseColor("#4A535C");
    private static final int RED = Color.parseColor("#D7263D");
    private static final int BLUE = Color.parseColor("#3E7CB1");
    private static final int WARN = Color.parseColor("#F0A202");

    private ConsumerIrManager ir;
    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable repeater;
    private boolean editMode = false;
    private TextView status, editToggle;
    private final Map<String, Button> buttons = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("remote", MODE_PRIVATE);
        ir = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);
        getWindow().setStatusBarColor(BG);
        setContentView(buildUi());

        if (ir == null || !ir.hasIrEmitter()) {
            new AlertDialog.Builder(this)
                    .setTitle("לא נמצא משדר אינפרא-אדום")
                    .setMessage("המכשיר לא מדווח על משדר IR. האפליקציה תיפתח, אבל לא תוכל לשלוח פקודות.")
                    .setPositiveButton("הבנתי", null)
                    .show();
        }
    }

    // ------------------------------------------------------------------ UI

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(12), dp(14), dp(16));
        scroll.addView(root);

        // header
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView title = new TextView(this);
        title.setText("Panasonic SC-XH105");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        header.addView(headerButton("🔍", v -> showFinder()));
        editToggle = headerButton("✎", v -> toggleEdit());
        header.addView(editToggle);
        header.addView(headerButton("⚙", v -> showSettings()));
        root.addView(header);

        // body of the remote
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        body.setPadding(dp(10), dp(12), dp(10), dp(12));
        GradientDrawable bodyBg = new GradientDrawable();
        bodyBg.setColor(BODY);
        bodyBg.setCornerRadius(dp(26));
        body.setBackground(bodyBg);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(10);
        root.addView(body, bodyLp);

        body.addView(row("POWER", "TV_POWER", "TV_INPUT"));
        body.addView(row("SUBTITLE", "SETUP", "TV_VOLUP"));
        body.addView(row("SRC_DVD", "AUDIO", "TV_VOLDN"));
        body.addView(row("SRC_USB", "SRC_AUX", "VOLUP"));
        body.addView(row("SRC_RADIO", "MUTE", "VOLDN"));
        body.addView(gap(8));
        body.addView(row("PREV", "STOP", "NEXT"));
        body.addView(row("REW", "PLAY", "FF"));
        body.addView(row("PAUSE", "", "EJECT"));
        body.addView(gap(8));
        body.addView(row("TOPMENU", "", "MENU"));
        body.addView(row("", "UP", ""));
        body.addView(row("LEFT", "OK", "RIGHT"));
        body.addView(row("", "DOWN", ""));
        body.addView(row("OPTION", "", "RETURN"));
        body.addView(gap(8));
        body.addView(row("SOUND", "SRD", "SLOW", "FRAME"));
        body.addView(gap(8));
        body.addView(row("N1", "N2", "N3"));
        body.addView(row("N4", "N5", "N6"));
        body.addView(row("N7", "N8", "N9"));
        body.addView(row("CANCEL", "N0", "N10"));

        TextView brand = new TextView(this);
        brand.setText("Panasonic\nTHEATER SYSTEM");
        brand.setTextColor(Color.parseColor("#AAB2BA"));
        brand.setGravity(Gravity.CENTER);
        brand.setPadding(0, dp(10), 0, 0);
        body.addView(brand);

        status = new TextView(this);
        status.setTextColor(Color.parseColor("#8FA3B5"));
        status.setTextSize(12);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(10), 0, 0);
        status.setText("כפתור עם מסגרת כתומה = קוד שעדיין לא אומת");
        root.addView(status);

        refreshKeyStyles();
        return scroll;
    }

    private TextView headerButton(String text, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(20);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        t.setOnClickListener(l);
        return t;
    }

    private View gap(int h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h)));
        return v;
    }

    private LinearLayout row(String... ids) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        for (String id : ids) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(54), 1);
            lp.setMargins(dp(5), dp(4), dp(5), dp(4));
            if (id.isEmpty()) {
                r.addView(new View(this), lp);
                continue;
            }
            r.addView(makeKey(IrCodes.KEYS.get(id)), lp);
        }
        return r;
    }

    private Button makeKey(final IrCodes.Key key) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(key.label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(key.label.length() > 6 ? 12 : 16);
        b.setPadding(0, 0, 0, 0);
        b.setStateListAnimator(null);
        buttons.put(key.id, b);

        b.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setPressed(true);
                    if (editMode) return true;
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    press(key);
                    return true;
                case MotionEvent.ACTION_UP:
                    v.setPressed(false);
                    stopRepeat();
                    if (editMode) showKeyEditor(key);
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    v.setPressed(false);
                    stopRepeat();
                    return true;
            }
            return false;
        });
        return b;
    }

    private void refreshKeyStyles() {
        for (Map.Entry<String, Button> e : buttons.entrySet()) {
            IrCodes.Key key = IrCodes.KEYS.get(e.getKey());
            int base = KEY;
            if (key.id.equals("POWER") || key.id.equals("TV_POWER")) base = RED;
            else if (key.id.startsWith("N") && key.id.length() <= 3 && !key.id.equals("NEXT")) base = KEY;
            else if ("PREV STOP NEXT REW PLAY FF PAUSE EJECT".contains(key.id)) base = BLUE;
            boolean known = IrCodes.resolve(prefs, key) != null;
            boolean trusted = key.verified || IrCodes.isCustom(prefs, key);
            e.getValue().setBackground(keyBackground(base, !(known && trusted)));
            e.getValue().setAlpha(known ? 1f : 0.55f);
        }
    }

    private StateListDrawable keyBackground(int color, boolean warn) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, roundRect(KEY_PRESSED, warn));
        s.addState(new int[]{}, roundRect(color, warn));
        return s;
    }

    private GradientDrawable roundRect(int color, boolean warn) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(14));
        if (warn) g.setStroke(dp(2), WARN);
        return g;
    }

    // ------------------------------------------------------------------ sending

    private void press(IrCodes.Key key) {
        int[] c = IrCodes.resolve(prefs, key);
        if (c == null) {
            toast("לכפתור " + key.label + " עדיין אין קוד. היכנס למצב עריכה (✎) כדי להגדיר אותו.");
            return;
        }
        send(c[0], c[1], c[2], key.label);
        if (key.repeat) {
            repeater = new Runnable() {
                @Override public void run() {
                    send(c[0], c[1], c[2], null);
                    handler.postDelayed(this, 140);
                }
            };
            handler.postDelayed(repeater, 450);
        }
    }

    private void stopRepeat() {
        if (repeater != null) handler.removeCallbacks(repeater);
        repeater = null;
    }

    private void send(int d, int s, int f, String label) {
        String desc = d + "." + s + " : " + f + "   [" + PanasonicIr.describe(d, s, f) + "]";
        if (label != null) status.setText((label.isEmpty() ? "" : label + "  →  ") + desc);
        if (ir == null || !ir.hasIrEmitter()) {
            if (label != null) toast("אין משדר IR במכשיר");
            return;
        }
        try {
            ir.transmit(PanasonicIr.CARRIER_HZ, PanasonicIr.pattern(d, s, f, 1));
        } catch (Exception ex) {
            toast("שגיאה בשליחה: " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ edit mode

    private void toggleEdit() {
        editMode = !editMode;
        editToggle.setTextColor(editMode ? WARN : Color.WHITE);
        status.setText(editMode ? "מצב עריכה: הקש על כפתור כדי לשנות את הקוד שלו" : "מצב רגיל");
    }

    private EditText numberField(String hint, int value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setGravity(Gravity.CENTER);
        if (value >= 0) e.setText(String.valueOf(value));
        return e;
    }

    private int readNum(EditText e, int fallback) {
        try {
            int v = Integer.parseInt(e.getText().toString().trim());
            return Math.max(0, Math.min(255, v));
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private LinearLayout labeledRow(String[] labels, View[] fields) {
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        for (int i = 0; i < fields.length; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView t = new TextView(this);
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            col.addView(t);
            col.addView(fields[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.setMargins(dp(4), 0, dp(4), 0);
            row.addView(col, lp);
        }
        return row;
    }

    private void showKeyEditor(final IrCodes.Key key) {
        int[] c = IrCodes.resolve(prefs, key);
        int g = key.id.equals("POWER") ? IrCodes.powerGroup(prefs) : key.group;
        final EditText d = numberField("Device", c != null ? c[0] : IrCodes.groupDevice(prefs, g));
        final EditText s = numberField("Sub", c != null ? c[1] : IrCodes.groupSub(prefs, g));
        final EditText f = numberField("Function", c != null ? c[2] : -1);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        TextView info = new TextView(this);
        info.setText("קבוצה: " + IrCodes.GROUP_NAMES[g] + (key.verified ? "" : "\nקוד ברירת המחדל לכפתור זה לא אומת."));
        box.addView(info);
        box.addView(labeledRow(new String[]{"Device", "Subdevice", "Function"}, new View[]{d, s, f}));

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("קוד לכפתור " + key.label)
                .setView(box)
                .setPositiveButton("שמור", (di, w) -> {
                    if (f.getText().toString().trim().isEmpty()) { toast("חסר מספר Function"); return; }
                    IrCodes.setCustom(prefs, key, readNum(d, 0), readNum(s, 0), readNum(f, 0));
                    refreshKeyStyles();
                    toast("נשמר");
                })
                .setNeutralButton("נסה", null)
                .setNegativeButton("ברירת מחדל", (di, w) -> {
                    IrCodes.clearCustom(prefs, key);
                    refreshKeyStyles();
                })
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            if (f.getText().toString().trim().isEmpty()) { toast("חסר מספר Function"); return; }
            send(readNum(d, 0), readNum(s, 0), readNum(f, 0), "בדיקה");
        }));
        dlg.show();
    }

    // ------------------------------------------------------------------ settings

    private void showSettings() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);

        final EditText[][] fields = new EditText[3][2];
        for (int g = 0; g < 3; g++) {
            TextView t = new TextView(this);
            t.setText(IrCodes.GROUP_NAMES[g] + "  (ברירת מחדל " + IrCodes.DEFAULT_DEVICE[g] + "." + IrCodes.DEFAULT_SUB[g] + ")");
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setPadding(0, dp(10), 0, 0);
            box.addView(t);
            fields[g][0] = numberField("Device", IrCodes.groupDevice(prefs, g));
            fields[g][1] = numberField("Sub", IrCodes.groupSub(prefs, g));
            box.addView(labeledRow(new String[]{"Device", "Subdevice"}, new View[]{fields[g][0], fields[g][1]}));
        }

        TextView pt = new TextView(this);
        pt.setText("הכפתור האדום (הדלקה/כיבוי) שולח בקבוצה:");
        pt.setPadding(0, dp(12), 0, 0);
        box.addView(pt);
        final RadioGroup rg = new RadioGroup(this);
        RadioButton rDvd = new RadioButton(this); rDvd.setText("DVD (176) – ברירת מחדל"); rDvd.setId(View.generateViewId());
        RadioButton rAmp = new RadioButton(this); rAmp.setText("מגבר (160)"); rAmp.setId(View.generateViewId());
        rg.addView(rDvd); rg.addView(rAmp);
        rg.check(IrCodes.powerGroup(prefs) == IrCodes.GROUP_AMP ? rAmp.getId() : rDvd.getId());
        box.addView(rg);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        new AlertDialog.Builder(this)
                .setTitle("הגדרות קודים")
                .setView(sv)
                .setPositiveButton("שמור", (di, w) -> {
                    for (int g = 0; g < 3; g++) {
                        IrCodes.setGroup(prefs, g, readNum(fields[g][0], IrCodes.DEFAULT_DEVICE[g]),
                                readNum(fields[g][1], IrCodes.DEFAULT_SUB[g]));
                    }
                    prefs.edit().putInt("power_group",
                            rg.getCheckedRadioButtonId() == rAmp.getId() ? IrCodes.GROUP_AMP : IrCodes.GROUP_DVD).apply();
                    refreshKeyStyles();
                    toast("נשמר");
                })
                .setNeutralButton("איפוס מלא", (di, w) -> new AlertDialog.Builder(this)
                        .setMessage("למחוק את כל השינויים ולחזור לקודי ברירת המחדל?")
                        .setPositiveButton("כן", (a, b) -> { prefs.edit().clear().apply(); refreshKeyStyles(); })
                        .setNegativeButton("לא", null).show())
                .setNegativeButton("ביטול", null)
                .show();
    }

    // ------------------------------------------------------------------ code finder

    private Runnable autoScan;

    private void showFinder() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);

        TextView help = new TextView(this);
        help.setText("כוון את הטלפון למערכת. בחר מה לסרוק, ולחץ \"הבא\" (או סריקה אוטומטית) עד שהמערכת מגיבה. "
                + "אחר כך שמור את הקוד לכפתור הרצוי.\n"
                + "דוגמה: לא עובד VOL+? השאר Device=160, Function=32 וסרוק Subdevice.");
        box.addView(help);

        final EditText d = numberField("Device", 160);
        final EditText s = numberField("Sub", 0);
        final EditText f = numberField("Function", 32);
        box.addView(labeledRow(new String[]{"Device", "Subdevice", "Function"}, new View[]{d, s, f}));

        final RadioGroup rg = new RadioGroup(this);
        rg.setOrientation(RadioGroup.HORIZONTAL);
        final RadioButton bySub = new RadioButton(this); bySub.setText("סרוק Subdevice"); bySub.setId(View.generateViewId());
        final RadioButton byFn = new RadioButton(this); byFn.setText("סרוק Function"); byFn.setId(View.generateViewId());
        rg.addView(bySub); rg.addView(byFn);
        rg.check(bySub.getId());
        box.addView(rg);

        final TextView now = new TextView(this);
        now.setGravity(Gravity.CENTER);
        now.setPadding(0, dp(8), 0, dp(8));
        box.addView(now);

        LinearLayout nav = new LinearLayout(this);
        nav.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        Button prev = new Button(this); prev.setText("◀ הקודם");
        Button sendB = new Button(this); sendB.setText("שלח");
        Button next = new Button(this); next.setText("הבא ▶");
        final Button auto = new Button(this); auto.setText("אוטו");
        for (Button b : new Button[]{prev, sendB, next, auto}) {
            nav.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        box.addView(nav);

        final Runnable fire = () -> {
            int dd = readNum(d, 0), ss = readNum(s, 0), ff = readNum(f, 0);
            send(dd, ss, ff, "סורק");
            now.setText("נשלח: " + dd + "." + ss + " : " + ff);
        };
        final Runnable step = () -> {
            EditText target = rg.getCheckedRadioButtonId() == bySub.getId() ? s : f;
            target.setText(String.valueOf((readNum(target, 0) + 1) % 256));
            fire.run();
        };

        prev.setOnClickListener(v -> {
            EditText target = rg.getCheckedRadioButtonId() == bySub.getId() ? s : f;
            target.setText(String.valueOf((readNum(target, 0) + 255) % 256));
            fire.run();
        });
        sendB.setOnClickListener(v -> fire.run());
        next.setOnClickListener(v -> step.run());
        auto.setOnClickListener(v -> {
            if (autoScan != null) {
                handler.removeCallbacks(autoScan);
                autoScan = null;
                auto.setText("אוטו");
                return;
            }
            auto.setText("עצור");
            autoScan = new Runnable() {
                @Override public void run() {
                    step.run();
                    handler.postDelayed(this, 1500);
                }
            };
            handler.post(autoScan);
        });

        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("מאתר קודים")
                .setView(box)
                .setPositiveButton("שמור לכפתור…", null)
                .setNegativeButton("סגור", null)
                .create();
        dlg.setOnDismissListener(x -> {
            if (autoScan != null) handler.removeCallbacks(autoScan);
            autoScan = null;
        });
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (autoScan != null) { handler.removeCallbacks(autoScan); autoScan = null; auto.setText("אוטו"); }
            chooseKeyAndSave(readNum(d, 0), readNum(s, 0), readNum(f, 0));
        }));
        dlg.show();
    }

    private void chooseKeyAndSave(final int d, final int s, final int f) {
        final List<IrCodes.Key> list = new ArrayList<>(IrCodes.KEYS.values());
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = list.get(i).label + "   (" + list.get(i).id + ")";
        new AlertDialog.Builder(this)
                .setTitle("לשמור " + d + "." + s + " : " + f + " לכפתור:")
                .setItems(names, (di, which) -> {
                    IrCodes.setCustom(prefs, list.get(which), d, s, f);
                    refreshKeyStyles();
                    toast("נשמר לכפתור " + list.get(which).label);
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopRepeat();
        if (autoScan != null) handler.removeCallbacks(autoScan);
        autoScan = null;
    }
}
