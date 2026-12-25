package com.yechiel.kupa;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    // key, label, default
    static final String[][] SETTINGS = {
        {"width", "רוחב הדפסה בנקודות (58 מ\"מ=384, 80 מ\"מ=576)", "384"},
        {"method", "שיטת חיבור: 0 רגיל, 1 לא מאובטח, 2 לפי ערוץ", "0"},
        {"channel", "מספר ערוץ (לשיטה 2)", "1"},
        {"uuid", "UUID (לשיטות 0 ו-1)", "00001101-0000-1000-8000-00805F9B34FB"},
        {"mode", "שיטת הדפסה: 0 GS v 0, ‏1 ESC *", "0"},
        {"connectWait", "המתנה אחרי חיבור (אלפיות שנייה)", "300"},
        {"strip", "גובה כל מקטע בשורות (שיטה 0)", "64"},
        {"delay", "השהיה בין מקטעים (אלפיות שנייה)", "40"},
        {"endWait", "המתנה לפני ניתוק (אלפיות שנייה)", "1500"},
        {"font", "גודל אותיות בקבלה", "28"},
        {"dark", "כהות (1 עד 254, גבוה = כהה יותר)", "140"},
        {"feed", "שורות ריקות בסוף", "4"},
        {"cut", "חיתוך נייר: 0 לא, 1 כן", "0"},
        {"bizId", "מספר עוסק", ""},
        {"startPage", "מספר עמוד התחלתי 1-400 (לפני הקבלה הראשונה)", "1"},
        {"margin", "כיול: שוליים בצדדים (נקודות)", "0"},
        {"offset", "כיול: הזזה ימינה (מינוס = שמאלה)", "0"}
    };

    String get(String key) {
        for (String[] d : SETTINGS)
            if (d[0].equals(key)) return prefs.getString(key, d[2]);
        return "";
    }

    int num(String key, int min, int max) {
        int v;
        try { v = Integer.parseInt(get(key).trim()); }
        catch (NumberFormatException x) {
            v = 0;
            for (String[] d : SETTINGS) if (d[0].equals(key)) v = Integer.parseInt(d[2]);
        }
        return Math.max(min, Math.min(max, v));
    }
    EditText customer, shop, product, price, paid;
    TextView result;
    Button print;
    SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("kupa", MODE_PRIVATE);
        LinearLayout row = new LinearLayout(this);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setPadding(16, 8, 16, 8);
        LinearLayout box = column(row);
        LinearLayout side = column(row);
        int text = InputType.TYPE_CLASS_TEXT;
        int number = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
        shop = field(box, "שם העסק", text);
        shop.setText(prefs.getString("shop", ""));
        customer = field(box, "לכבוד (שם הלקוח, לא חובה)", text);
        product = field(box, "שם המוצר", text);
        price = field(box, "מחיר המוצר (₪)", number);
        paid = field(box, "הסכום שהתקבל (₪)", number);
        result = new TextView(this);
        result.setTextSize(36);
        result.setGravity(Gravity.CENTER);
        side.addView(result);
        print = button(side, "הדפס קבלה", new View.OnClickListener() {
            public void onClick(View v) { printReceipt(); }
        });
        button(side, "לקוח חדש", new View.OnClickListener() {
            public void onClick(View v) {
                customer.setText(""); product.setText(""); price.setText(""); paid.setText("");
                product.requestFocus();
            }
        });
        button(side, "דוחות", new View.OnClickListener() {
            public void onClick(View v) { Extra.reports(MainActivity.this); }
        });
        button(side, "הגדרות", new View.OnClickListener() {
            public void onClick(View v) { settings(); }
        });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(row);
        setContentView(scroll);

        TextWatcher watcher = new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            public void onTextChanged(CharSequence s, int a, int c, int d) {}
            public void afterTextChanged(Editable e) { beep(); update(); }
        };
        customer.addTextChangedListener(watcher);
        product.addTextChangedListener(watcher);
        shop.addTextChangedListener(watcher);
        price.addTextChangedListener(watcher);
        paid.addTextChangedListener(watcher);
        update();
    }

    ToneGenerator tone;

    void beep() {
        if (!prefs.getBoolean("beep", true)) return;
        try {
            if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 80);
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 40);
        } catch (RuntimeException ignored) {}
    }

    @Override
    protected void onDestroy() {
        if (tone != null) tone.release();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int code, int res, Intent data) {
        if (res == RESULT_OK && data != null && data.getData() != null)
            Extra.picked(this, code, data.getData());
    }

    CheckBox check(LinearLayout box, String label, final String key, boolean def) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextSize(20);
        c.setChecked(prefs.getBoolean(key, def));
        c.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton b, boolean on) {
                prefs.edit().putBoolean(key, on).apply();
                update();
            }
        });
        box.addView(c);
        return c;
    }

    int pref(String key, int def, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(prefs.getString(key, "" + def).trim()))); }
        catch (NumberFormatException x) { return def; }
    }

    LinearLayout column(LinearLayout row) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(16, 0, 16, 0);
        row.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        return c;
    }

    void settings() {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(24, 8, 24, 8);
        button(box, "בחר מדפסת", new View.OnClickListener() {
            public void onClick(View v) { choosePrinter(); }
        });
        check(box, "הדפס גם העתק למוכר", "copy", true);
        check(box, "סכום העודף באדום", "red", true);
        check(box, "צפצוף בהקשה", "beep", true);
        button(box, "הערות ותמונה", new View.OnClickListener() {
            public void onClick(View v) { Extra.notes(MainActivity.this); }
        });
        final EditText[] inputs = new EditText[SETTINGS.length];
        for (int i = 0; i < SETTINGS.length; i++) {
            TextView label = new TextView(this);
            label.setText(SETTINGS[i][1]);
            box.addView(label);
            inputs[i] = field(box, SETTINGS[i][2], InputType.TYPE_CLASS_TEXT);
            inputs[i].setText(get(SETTINGS[i][0]));
        }
        final Runnable save = new Runnable() {
            public void run() {
                SharedPreferences.Editor e = prefs.edit();
                for (int i = 0; i < inputs.length; i++)
                    e.putString(SETTINGS[i][0], inputs[i].getText().toString().trim());
                e.apply();
            }
        };
        button(box, "שמור והדפס ניסיון", new View.OnClickListener() {
            public void onClick(View v) {
                save.run();
                print(new String[] {"הדפסת ניסיון", "אבגדהוזחטיכלמנסעפצקרשת",
                        "0123456789 ₪", "------------------------"});
            }
        });
        button(box, "החזר ברירת מחדל", new View.OnClickListener() {
            public void onClick(View v) {
                for (int i = 0; i < inputs.length; i++) inputs[i].setText(SETTINGS[i][2]);
            }
        });
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this).setTitle("הגדרות").setView(scroll)
            .setPositiveButton("שמור", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { save.run(); }
            })
            .setNegativeButton("סגור", null).show();
    }

    EditText field(LinearLayout box, String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(type);
        e.setTextSize(24);
        e.setSingleLine(true);
        e.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        box.addView(e);
        return e;
    }

    Button button(LinearLayout box, String label, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setTextSize(24);
        btn.setOnClickListener(l);
        box.addView(btn);
        return btn;
    }

    BigDecimal num(EditText e) {
        try { return new BigDecimal(e.getText().toString().trim()); }
        catch (NumberFormatException x) { return null; }
    }

    String money(BigDecimal v) {
        return v.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString() + " ₪";
    }

    void update() {
        result.setTextColor(prefs.getBoolean("red", true) ? Color.RED : shop.getCurrentTextColor());
        BigDecimal p = num(price), r = num(paid);
        if (p == null || r == null) { result.setText(""); return; }
        BigDecimal change = r.subtract(p);
        result.setText(change.signum() < 0 ? "חסר: " + money(change.negate())
                                           : "עודף ללקוח: " + money(change));
    }

    BluetoothAdapter adapter() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled()) { toast("יש להדליק בלוטוס"); return null; }
        return a;
    }

    void choosePrinter() {
        BluetoothAdapter a = adapter();
        if (a == null) return;
        final List<BluetoothDevice> list = new ArrayList<BluetoothDevice>(a.getBondedDevices());
        if (list.isEmpty()) { toast("קודם צמד את המדפסת בהגדרות הבלוטוס"); return; }
        String[] names = new String[list.size()];
        for (int i = 0; i < names.length; i++) names[i] = list.get(i).getName();
        new AlertDialog.Builder(this).setTitle("בחר מדפסת")
            .setItems(names, new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int i) {
                    prefs.edit().putString("mac", list.get(i).getAddress()).apply();
                }
            }).show();
    }

    void printReceipt() {
        BigDecimal p = num(price), r = num(paid);
        String name = product.getText().toString().trim();
        if (name.length() == 0 || p == null || r == null) { toast("מלא את כל השדות"); return; }
        if (r.compareTo(p) < 0) { toast("הסכום שהתקבל קטן מהמחיר"); return; }
        final String business = shop.getText().toString().trim();
        prefs.edit().putString("shop", business).apply();
        final Date when = new Date();
        final int count = prefs.getInt("count", 0);
        int first = count == 0 ? num("startPage", 1, 400) - 1 : prefs.getInt("first", 0);
        final int firstPage = first;
        final String number = String.format(Locale.US, "%06d/%d", (first + count / 8) % 400 + 1, count % 8 + 1);
        String cust = customer.getText().toString().trim();
        String id = get("bizId").trim();
        String[] lines = {
            "", business, "עוסק זעיר פטור ממע\"מ", id.length() == 0 ? "" : "מס' עוסק: " + id,
            "קבלה מס' " + number,
            "תאריך: " + new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(when),
            cust.length() == 0 ? "" : "לכבוד: " + cust,
            "------------------------", "מוצר: " + name,
            "סה\"כ: " + money(p), "התקבל: " + money(r), "עודף: " + money(r.subtract(p)),
            "------------------------", "חתימה: ______________", "תודה רבה!" };
        lines[0] = "מקור ללקוח";
        Bitmap original = render(lines, true);
        Bitmap[] all = { original };
        if (prefs.getBoolean("copy", true)) {
            lines[0] = "העתק למוכר";
            all = new Bitmap[] { original, render(lines, true) };
        }
        final String[] row = {
            new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(when),
            new SimpleDateFormat("HH:mm", Locale.US).format(when), number, cust, name,
            p.setScale(2, BigDecimal.ROUND_HALF_UP).toPlainString(), r.toPlainString(),
            r.subtract(p).toPlainString() };
        job(new Runnable() {
            public void run() {
                prefs.edit().putInt("count", count + 1).putInt("first", firstPage).apply();
                Extra.log(MainActivity.this, row);
            }
        }, all);
    }

    BluetoothSocket open(BluetoothDevice d) throws Exception {
        int method = num("method", 0, 2);
        if (method == 2)
            return (BluetoothSocket) d.getClass().getMethod("createRfcommSocket", int.class)
                    .invoke(d, num("channel", 1, 30));
        UUID id = UUID.fromString(get("uuid").trim());
        return method == 1 ? d.createInsecureRfcommSocketToServiceRecord(id)
                           : d.createRfcommSocketToServiceRecord(id);
    }

    void print(String[] lines) {
        job(null, render(lines, false));
    }

    // onFirst runs once the first copy (the original) was sent
    void job(final Runnable onFirst, final Bitmap... bmps) {
        final BluetoothAdapter a = adapter();
        if (a == null) return;
        final String mac = prefs.getString("mac", null);
        if (mac == null) { choosePrinter(); return; }
        print.setEnabled(false);
        new Thread() {
            public void run() {
                String error = null, step = "חיבור";
                BluetoothSocket s = null;
                try {
                    a.cancelDiscovery();
                    s = open(a.getRemoteDevice(mac));
                    s.connect();
                    Thread.sleep(num("connectWait", 0, 10000));
                    step = "שליחה";
                    for (int i = 0; i < bmps.length; i++) {
                        send(s.getOutputStream(), bmps[i]);
                        if (i == 0 && onFirst != null) runOnUiThread(onFirst);
                        Thread.sleep(500);
                    }
                    Thread.sleep(num("endWait", 0, 20000));
                } catch (Exception e) {
                    error = "נכשל בשלב: " + step + "\n" + e;
                } finally {
                    try { if (s != null) s.close(); } catch (Exception ignored) {}
                }
                final String m = error;
                runOnUiThread(new Runnable() {
                    public void run() {
                        print.setEnabled(true);
                        if (m == null) toast("נשלח למדפסת");
                        else new AlertDialog.Builder(MainActivity.this).setTitle("שגיאת הדפסה")
                                .setMessage(m).setPositiveButton("אישור", null).show();
                    }
                });
            }
        }.start();
    }

    // Hebrew is drawn as a picture, so the printer needs no Hebrew font
    Bitmap render(String[] lines, boolean footer) {
        TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        int width = num("width", 128, 832) / 8 * 8;
        paint.setTextSize(num("font", 12, 80));
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        int margin = num("margin", 0, width / 4), inner = width - 2 * margin;
        List<StaticLayout> parts = new ArrayList<StaticLayout>();
        for (String line : lines) if (line.length() > 0) parts.add(layout(line, paint, inner));
        Bitmap pic = null;
        if (footer) {
            String notes = prefs.getString("notes", "").trim();
            if (notes.length() > 0) parts.add(layout(notes, paint, inner));
            String art = prefs.getString("art", "");
            if (art.length() > 0) {
                TextPaint mono = new TextPaint(Paint.ANTI_ALIAS_FLAG);
                mono.setTypeface(Typeface.MONOSPACE);
                mono.setTextSize(pref("artFont", 20, 8, 60));
                parts.add(layout(art, mono, inner));
            }
            pic = Extra.picture(this, inner);
        }
        int height = 10 + (pic == null ? 0 : pic.getHeight());
        for (StaticLayout l : parts) height += l.getHeight();
        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);
        c.translate(margin + num("offset", -200, 200), 0);
        for (StaticLayout l : parts) { l.draw(c); c.translate(0, l.getHeight()); }
        if (pic != null) c.drawBitmap(pic, (inner - pic.getWidth()) / 2, 0, null);
        return bmp;
    }

    StaticLayout layout(String text, TextPaint paint, int w) {
        return new StaticLayout(text, paint, w, Layout.Alignment.ALIGN_CENTER, 1f, 4f, false);
    }

    boolean black(Bitmap b, int x, int y, int dark) {
        return y < b.getHeight() && Color.red(b.getPixel(x, y)) < dark;
    }

    void send(OutputStream out, Bitmap bmp) throws Exception {
        out.write(new byte[] {27, 64}); // reset
        int w = bmp.getWidth(), bytes = w / 8;
        int dark = num("dark", 1, 254), delay = num("delay", 0, 2000);
        boolean columns = num("mode", 0, 1) == 1;
        int step = columns ? 24 : num("strip", 1, 255);
        if (columns) out.write(new byte[] {27, 51, 24}); // line spacing 24
        for (int top = 0; top < bmp.getHeight(); top += step) {
            if (columns) { // ESC * 33
                out.write(new byte[] {27, 42, 33, (byte) w, (byte) (w >> 8)});
                byte[] data = new byte[w * 3];
                for (int x = 0; x < w; x++)
                    for (int y = 0; y < 24; y++)
                        if (black(bmp, x, top + y, dark))
                            data[x * 3 + y / 8] |= (byte) (0x80 >> (y % 8));
                out.write(data);
                out.write(10);
            } else { // GS v 0
                int h = Math.min(step, bmp.getHeight() - top);
                out.write(new byte[] {29, 118, 48, 0, (byte) bytes, 0, (byte) h, 0});
                byte[] data = new byte[bytes * h];
                for (int y = 0; y < h; y++)
                    for (int x = 0; x < w; x++)
                        if (black(bmp, x, top + y, dark))
                            data[y * bytes + x / 8] |= (byte) (0x80 >> (x % 8));
                out.write(data);
            }
            out.flush();
            Thread.sleep(delay);
        }
        out.write(new byte[] {27, 50}); // default line spacing
        for (int i = num("feed", 0, 20); i > 0; i--) out.write(10);
        if (num("cut", 0, 1) == 1) out.write(new byte[] {29, 86, 66, 0});
        out.flush();
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
