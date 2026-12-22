package com.yechiel.wheel;

import android.app.*;
import android.content.DialogInterface;
import android.content.pm.ActivityInfo;
import android.content.pm.ActivityInfo;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;

public class MainActivity extends Activity {
    private final ArrayList<File> images = new ArrayList<File>();
    private final Handler handler = new Handler();
    private TextView number;
    private ImageView picture;
    private Button load;
    private int index = -1;
    private boolean running = false, showing = false;

    private final Runnable tick = new Runnable() {
        public void run() {
            index = (index + 1) % images.size();
            // Display the running image number, not the file name.
            number.setText(String.valueOf(index + 1));
            handler.postDelayed(this, 60); // speed in milliseconds
        }
    };
    private final Runnable resume = new Runnable() {
        public void run() { start(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        // Keep the app and image display in landscape orientation.
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout root = new FrameLayout(this);
        number = new TextView(this);
        number.setTextSize(64);
        number.setTextColor(Color.YELLOW);
        number.setGravity(Gravity.CENTER);
        picture = new ImageView(this);
        picture.setBackgroundColor(Color.BLACK);
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        picture.setVisibility(View.GONE);
        load = new Button(this);
        load.setText("טען תיקיית תמונות");
        load.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { browse(Environment.getExternalStorageDirectory()); }
        });
        root.addView(number, new FrameLayout.LayoutParams(-1, -1));
        root.addView(load, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        root.addView(picture, new FrameLayout.LayoutParams(-1, -1));
        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pick(); }
        });
        setContentView(root);
        load.requestFocus();
    }

    private static boolean isImage(File f) {
        String n = f.getName().toLowerCase(Locale.US);
        return f.isFile() && (n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                || n.endsWith(".bmp") || n.endsWith(".gif") || n.endsWith(".webp"));
    }

    private void browse(final File dir) {
        final ArrayList<File> dirs = new ArrayList<File>();
        ArrayList<String> names = new ArrayList<String>();
        if (dir.getParentFile() != null) { dirs.add(dir.getParentFile()); names.add(".. (למעלה)"); }
        File[] all = dir.listFiles();
        int count = 0;
        if (all != null) {
            Arrays.sort(all);
            for (File f : all) {
                if (f.isDirectory()) { dirs.add(f); names.add(f.getName()); }
                else if (isImage(f)) count++;
            }
        }
        new AlertDialog.Builder(this)
            .setTitle(dir.getName() + " (" + count + " תמונות)")
            .setItems(names.toArray(new String[0]), new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int i) { browse(dirs.get(i)); }
            })
            .setPositiveButton("בחר תיקייה זו", new DialogInterface.OnClickListener() {
                public void onClick(DialogInterface d, int i) { loadFolder(dir); }
            })
            .show();
    }

    private void loadFolder(File dir) {
        stop();
        images.clear();
        File[] all = dir.listFiles();
        if (all != null) for (File f : all) if (isImage(f)) images.add(f);
        if (images.isEmpty()) {
            Toast.makeText(this, "אין תמונות בתיקייה", Toast.LENGTH_LONG).show();
            load.setVisibility(View.VISIBLE);
            return;
        }
        // numeric order: 2 comes before 10
        Collections.sort(images, new Comparator<File>() {
            public int compare(File a, File b) { return key(a).compareTo(key(b)); }
        });
        // Start before the first item so the first displayed image is numbered 1.
        index = -1;
        load.setVisibility(View.GONE);
        start();
    }

    private static String key(File f) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+").matcher(f.getName());
        StringBuffer s = new StringBuffer();
        while (m.find()) m.appendReplacement(s, String.format(Locale.US, "%20s", m.group()).replace(' ', '0'));
        m.appendTail(s);
        return s.toString();
    }

    private void start() {
        stop();
        picture.setVisibility(View.GONE);
        picture.setImageDrawable(null);
        if (!images.isEmpty()) { running = true; handler.post(tick); }
    }

    private void stop() {
        handler.removeCallbacks(tick);
        handler.removeCallbacks(resume);
        running = false;
        showing = false;
    }

    private void pick() {
        if (!running) return;
        stop();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        String path = images.get(index).getPath();
        BitmapFactory.decodeFile(path, o);
        int size = 1;
        while (Math.max(o.outWidth, o.outHeight) / size > 1024) size *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = size;
        picture.setImageBitmap(BitmapFactory.decodeFile(path, o));
        picture.setVisibility(View.VISIBLE);
        showing = true;
        handler.postDelayed(resume, 10000);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean system = k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_VOLUME_UP
                || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_POWER;
        if (!system && (running || showing)) {
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
                if (k == KeyEvent.KEYCODE_MENU) {
                    stop();
                    picture.setVisibility(View.GONE);
                    load.setVisibility(View.VISIBLE);
                    load.requestFocus();
                } else pick();
            }
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    @Override protected void onPause() { super.onPause(); stop(); }
    @Override protected void onResume() {
        super.onResume();
        if (!images.isEmpty() && load.getVisibility() != View.VISIBLE) start();
    }
}
