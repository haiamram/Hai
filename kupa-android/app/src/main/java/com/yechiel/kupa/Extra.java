package com.yechiel.kupa;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Environment;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.math.BigDecimal;
import java.util.*;

// Receipt log, reports and notes/picture screen
class Extra {
    static String now(String f) { return new SimpleDateFormat(f, Locale.US).format(new Date()); }

    static File folder() {
        File d = new File(Environment.getExternalStorageDirectory(), "Kupa");
        d.mkdirs();
        return d;
    }

    static void write(File f, String s, boolean append) throws IOException {
        Writer w = new OutputStreamWriter(new FileOutputStream(f, append), "UTF-8");
        try { w.write(s); } finally { w.close(); }
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[4096];
        for (int n; (n = in.read(b)) > 0 && o.size() < 20000; ) o.write(b, 0, n);
        in.close();
        return o.toString("UTF-8");
    }

    // columns: date, time, number, customer, product, price, paid, change
    static void log(MainActivity a, String[] row) {
        StringBuilder s = new StringBuilder();
        for (String v : row) s.append(v.replace('\t', ' ').replace('\n', ' ')).append('\t');
        s.append('\n');
        android.util.Log.i("Kupa", s.toString());
        try { write(new File(a.getFilesDir(), "log.txt"), s.toString(), true); }
        catch (IOException e) { a.toast("שגיאה בשמירה ליומן: " + e); }
        try { write(new File(folder(), "log-backup.txt"), s.toString(), true); }
        catch (IOException e) { a.toast("הגיבוי נכשל: " + e); }
    }

    static List<String[]> rows(MainActivity a, String prefix) {
        List<String[]> list = new ArrayList<String[]>();
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(
                    new FileInputStream(new File(a.getFilesDir(), "log.txt")), "UTF-8"));
            for (String line; (line = r.readLine()) != null; ) {
                String[] c = line.split("\t", -1);
                if (c.length >= 8 && c[0].startsWith(prefix)) list.add(c);
            }
            r.close();
        } catch (IOException ignored) {}
        return list;
    }

    static BigDecimal sum(List<String[]> list) {
        BigDecimal t = BigDecimal.ZERO;
        for (String[] c : list) t = t.add(new BigDecimal(c[5]));
        return t;
    }

    static String top(List<String[]> list, int kind) {
        Map<String, Integer> m = new HashMap<String, Integer>();
        String best = "-";
        int max = 0;
        String[] days = {"ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת"};
        for (String[] c : list) {
            String k = c[4];
            if (kind == 1) k = c[1].substring(0, 2) + ":00";
            if (kind == 2) {
                String[] d = c[0].split("-");
                k = days[new GregorianCalendar(Integer.parseInt(d[0]), Integer.parseInt(d[1]) - 1,
                        Integer.parseInt(d[2])).get(Calendar.DAY_OF_WEEK) - 1];
            }
            int n = m.containsKey(k) ? m.get(k) + 1 : 1;
            m.put(k, n);
            if (n > max) { max = n; best = k + " (" + n + ")"; }
        }
        return best;
    }

    static String summary(List<String[]> l) {
        return "קבלות: " + l.size() + "\nסך הכל: " + sum(l).toPlainString() + " ₪"
                + "\nהמוצר הנמכר ביותר: " + top(l, 0) + "\nהשעה העמוסה: " + top(l, 1)
                + "\nהיום העמוס בשבוע: " + top(l, 2);
    }

    static void show(MainActivity a, String title, String text) {
        new AlertDialog.Builder(a).setTitle(title).setMessage(text).setPositiveButton("סגור", null).show();
    }

    static void reports(final MainActivity a) {
        final TreeSet<String> set = new TreeSet<String>(Collections.reverseOrder());
        for (String[] c : rows(a, "")) set.add(c[0].substring(0, 7));
        final List<String> months = new ArrayList<String>(set);
        String[] items = new String[months.size() + 1];
        items[0] = "דוח היום";
        for (int i = 0; i < months.size(); i++) items[i + 1] = "דוח חודש " + months.get(i);
        new AlertDialog.Builder(a).setTitle("דוחות").setItems(items, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int i) {
                if (i == 0) {
                    List<String[]> l = rows(a, now("yyyy-MM-dd"));
                    StringBuilder s = new StringBuilder(summary(l)).append("\n");
                    for (String[] c : l)
                        s.append("\n").append(c[1]).append("  ").append(c[2]).append("  ").append(c[4]).append("  ").append(c[5]).append(" ₪");
                    show(a, "דוח " + now("dd/MM/yyyy"), s.toString());
                } else month(a, months.get(i - 1));
            }
        }).show();
    }

    static String tr(String... cells) {
        StringBuilder s = new StringBuilder("<tr>");
        for (String c : cells)
            s.append("<td>").append(c.replace("&", "&amp;").replace("<", "&lt;")).append("</td>");
        return s.append("</tr>").toString();
    }

    static void month(final MainActivity a, final String m) {
        final List<String[]> l = rows(a, m);
        Map<String, List<String[]>> days = new TreeMap<String, List<String[]>>();
        for (String[] c : l) {
            if (!days.containsKey(c[0])) days.put(c[0], new ArrayList<String[]>());
            days.get(c[0]).add(c);
        }
        StringBuilder text = new StringBuilder(summary(l)).append("\n");
        final StringBuilder h = new StringBuilder("<html dir='rtl'><meta charset='utf-8'><style>body{font-family:Arial}table{border-collapse:collapse;width:100%;margin-bottom:24px}td{border:1px solid #000;padding:4px}thead{font-weight:bold}</style>");
        h.append("<h2>ריכוז תקבולים חודשי ").append(m).append("</h2><p>").append(a.shop.getText().toString().replace("<", "&lt;"))
         .append(" | עוסק פטור ").append(a.prefs.getString("bizId", "").replace("<", "&lt;"))
         .append("</p><table><thead>").append(tr("תאריך", "מקבלה", "עד קבלה", "כמות", "סך ביום ₪")).append("</thead>");
        for (Map.Entry<String, List<String[]>> e : days.entrySet()) {
            List<String[]> d = e.getValue();
            h.append(tr(e.getKey(), d.get(0)[2], d.get(d.size() - 1)[2], "" + d.size(), sum(d).toPlainString()));
            text.append("\n").append(e.getKey()).append(":  ").append(sum(d).toPlainString()).append(" ₪");
        }
        h.append(tr("סך הכל לחודש", "", "", "" + l.size(), sum(l).toPlainString()))
         .append("</table><h3>פירוט קבלות</h3><table><thead>").append(tr("תאריך", "שעה", "מס' קבלה", "לקוח", "מוצר", "סכום ₪")).append("</thead>");
        for (String[] c : l) h.append(tr(c[0], c[1], c[2], c[3], c[4], c[5]));
        h.append("</table>");
        new AlertDialog.Builder(a).setTitle("חודש " + m).setMessage(text.toString())
            .setPositiveButton("ייצא להדפסה", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) {
                    File f = new File(folder(), "report-" + m + ".html");
                    try { write(f, h.toString(), false); show(a, "נשמר", f.getAbsolutePath()); }
                    catch (IOException e) { show(a, "שגיאה", e.toString()); }
                }
            }).setNegativeButton("סגור", null).show();
    }

    static void notes(final MainActivity a) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        final String[][] f = {{"notes", "הערות / אתר (יודפס בסוף הקבלה)", ""},
                {"imgWidth", "רוחב התמונה באחוזים", "70"}, {"imgDark", "כהות התמונה 1-254", "128"},
                {"artFont", "גודל אותיות של קובץ הציור", "20"}};
        final EditText[] in = new EditText[f.length];
        for (int i = 0; i < f.length; i++) {
            TextView t = new TextView(a);
            t.setText(f[i][1]);
            box.addView(t);
            in[i] = new EditText(a);
            in[i].setText(a.prefs.getString(f[i][0], f[i][2]));
            if (i > 0) in[i].setInputType(InputType.TYPE_CLASS_NUMBER);
            box.addView(in[i]);
        }
        final Runnable save = new Runnable() {
            public void run() {
                SharedPreferences.Editor e = a.prefs.edit();
                for (int i = 0; i < f.length; i++) e.putString(f[i][0], in[i].getText().toString());
                e.apply();
            }
        };
        a.button(box, "העלה תמונה", new View.OnClickListener() {
            public void onClick(View v) { pick(a, "image/*", 1); }
        });
        a.button(box, "העלה קובץ txt", new View.OnClickListener() {
            public void onClick(View v) { pick(a, "text/plain", 2); }
        });
        a.button(box, "מחק תמונה וקובץ", new View.OnClickListener() {
            public void onClick(View v) {
                new File(a.getFilesDir(), "image").delete();
                a.prefs.edit().remove("art").apply();
                a.toast("נמחק");
            }
        });
        a.button(box, "הדפס דוגמה", new View.OnClickListener() {
            public void onClick(View v) { save.run(); a.job(null, a.render(new String[] {"דוגמה"}, true)); }
        });
        ScrollView s = new ScrollView(a);
        s.addView(box);
        new AlertDialog.Builder(a).setTitle("הערות ותמונה").setView(s)
            .setPositiveButton("שמור", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int w) { save.run(); }
            }).setNegativeButton("סגור", null).show();
    }

    static void pick(MainActivity a, String type, int code) {
        try { a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType(type), code); }
        catch (ActivityNotFoundException e) { a.toast("אין בפלאפון תוכנה לבחירת קבצים"); }
    }

    static void picked(MainActivity a, int code, Uri uri) {
        try {
            InputStream in = a.getContentResolver().openInputStream(uri);
            if (code == 2) a.prefs.edit().putString("art", read(in)).apply();
            else {
                OutputStream out = new FileOutputStream(new File(a.getFilesDir(), "image"));
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                in.close();
                out.close();
            }
            a.toast("נטען");
        } catch (Exception e) { a.toast("הטעינה נכשלה: " + e); }
    }

    // picture converted to pure black and white at the chosen width
    static Bitmap picture(MainActivity a, int width) {
        String path = new File(a.getFilesDir(), "image").getAbsolutePath();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        if (o.outWidth <= 0) return null;
        o.inSampleSize = Math.max(1, o.outWidth / width);
        o.inJustDecodeBounds = false;
        Bitmap src = BitmapFactory.decodeFile(path, o);
        if (src == null) return null;
        int w = Math.max(8, width * a.pref("imgWidth", 70, 10, 100) / 100);
        int h = Math.max(1, Math.min(800, src.getHeight() * w / src.getWidth()));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        c.drawBitmap(src, null, new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
        int limit = a.pref("imgDark", 128, 1, 254);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int p = b.getPixel(x, y);
                int g = (Color.red(p) * 3 + Color.green(p) * 6 + Color.blue(p)) / 10;
                b.setPixel(x, y, g < limit ? Color.BLACK : Color.WHITE);
            }
        return b;
    }
}
