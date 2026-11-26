package com.ofx.apkdumper;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int REQ_WRITE = 7;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView targetView;
    private TextView logView;
    private LinearLayout chipRow;
    private String targetPkg;

    private static final class AppEntry {
        final String label;
        final String pkg;

        AppEntry(String label, String pkg) {
            this.label = label;
            this.pkg = pkg;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        if (Build.VERSION.SDK_INT <= 29 &&
                checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_WRITE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshTarget();
    }

    private void buildUi() {
        int pad = dp(40);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xff101014);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("APK DUMPER  //  ofx");
        title.setTextSize(28f);
        title.setTextColor(0xff67e8f9);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        targetView = new TextView(this);
        targetView.setText("TARGET // scanning");
        targetView.setTextSize(19f);
        targetView.setTextColor(0xfff8fafc);
        targetView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams targetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        targetLp.setMargins(0, dp(26), 0, dp(8));
        root.addView(targetView, targetLp);

        chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setGravity(Gravity.CENTER);
        root.addView(chipRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button extract = new Button(this);
        extract.setText("EXTRACT APK");
        extract.setTextSize(24f);
        extract.setAllCaps(true);
        extract.setBackgroundColor(0xff06b6d4);
        extract.setTextColor(0xff081317);
        LinearLayout.LayoutParams extractLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190));
        extractLp.setMargins(0, dp(34), 0, dp(18));
        root.addView(extract, extractLp);
        extract.setOnClickListener(v -> new Thread(() -> doExtract(targetPkg)).start());

        LinearLayout permRow = new LinearLayout(this);
        permRow.setOrientation(LinearLayout.HORIZONTAL);
        permRow.setGravity(Gravity.CENTER);

        Button usageBtn = smallButton("USAGE ACCESS");
        usageBtn.setOnClickListener(v -> openSettings(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        permRow.addView(usageBtn);

        Button fileBtn = smallButton("ALL FILES ACCESS");
        fileBtn.setOnClickListener(v -> openAllFilesSettings());
        permRow.addView(fileBtn);

        Button pickBtn = smallButton("PICK APP");
        pickBtn.setOnClickListener(v -> showPicker());
        permRow.addView(pickBtn);

        root.addView(permRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        logView = new TextView(this);
        logView.setTextSize(15f);
        logView.setTextColor(0xff94a3b8);
        logView.setText("ready.\n1) give usage access to auto-detect the open game\n" +
                "2) give all files access to dump apk + obb to Download/APKDump\n" +
                "3) open the game, come back here, press EXTRACT APK\n\n");

        ScrollView scroller = new ScrollView(this);
        scroller.setBackgroundColor(0xff08080b);
        scroller.addView(logView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams logLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        logLp.setMargins(0, dp(24), 0, 0);
        root.addView(scroller, logLp);

        setContentView(root);
    }

    private Button smallButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13f);
        b.setAllCaps(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), 0, dp(4), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void openSettings(String action) {
        try {
            startActivity(new Intent(action));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void openAllFilesSettings() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
    }

    private boolean hasUsageAccess() {
        AppOpsManager ops = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        int mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(), getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private void refreshTarget() {
        PackageManager pm = getPackageManager();
        List<AppEntry> found = new ArrayList<>();

        if (hasUsageAccess()) {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
            long now = System.currentTimeMillis();
            List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST,
                    now - 3L * 24 * 60 * 60 * 1000, now);
            if (stats != null) {
                Collections.sort(stats, (a, b) -> Long.compare(b.getLastTimeUsed(), a.getLastTimeUsed()));
                for (UsageStats s : stats) {
                    String pkg = s.getPackageName();
                    if (pkg.equals(getPackageName())) continue;
                    try {
                        ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                        found.add(new AppEntry(pm.getApplicationLabel(ai).toString(), pkg));
                    } catch (Exception ignored) {
                    }
                    if (found.size() >= 6) break;
                }
            }
        }

        chipRow.removeAllViews();
        for (AppEntry e : found) {
            Button chip = new Button(this);
            chip.setText(e.label);
            chip.setTextSize(13f);
            chip.setAllCaps(false);
            chip.setOnClickListener(v -> selectTarget(e));
            chipRow.addView(chip, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(90)));
        }

        if (!found.isEmpty()) {
            selectTarget(found.get(0));
        } else {
            targetPkg = null;
            targetView.setText("TARGET // none — tap PICK APP");
        }
    }

    private void selectTarget(AppEntry e) {
        targetPkg = e.pkg;
        targetView.setText("TARGET // " + e.label + "\n" + e.pkg);
    }

    private void showPicker() {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        final List<AppEntry> entries = new ArrayList<>();
        for (ApplicationInfo ai : apps) {
            if (ai.packageName.equals(getPackageName())) continue;
            CharSequence label = pm.getApplicationLabel(ai);
            if (label == null || label.length() == 0) continue;
            entries.add(new AppEntry(label.toString(), ai.packageName));
        }
        Collections.sort(entries, (a, b) -> a.label.compareToIgnoreCase(b.label));
        String[] names = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) names[i] = entries.get(i).label;
        new AlertDialog.Builder(this)
                .setTitle("Pick installed app")
                .setItems(names, (dialog, i) -> selectTarget(entries.get(i)))
                .show();
    }

    private boolean canWriteShared() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void log(final String line) {
        ui.post(() -> {
            logView.append(line + "\n");
            ViewParent parent = logView.getParent();
            if (parent instanceof android.widget.ScrollView) {
                ((android.widget.ScrollView) parent).fullScroll(ScrollView.FOCUS_DOWN);
            }
        });
    }

    private void doExtract(String pkg) {
        if (pkg == null) {
            log("ERROR: no target. tap PICK APP or grant USAGE ACCESS.");
            return;
        }

        try {
            PackageManager pm = getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            String label = pm.getApplicationLabel(ai).toString();
            String version = "?";
            try {
                PackageInfo pi = pm.getPackageInfo(pkg, 0);
                version = pi.versionName == null ? "?" : pi.versionName;
            } catch (Exception ignored) {
            }

            log("---- " + stamp() + " ----");
            log("package : " + pkg);
            log("label   : " + label);
            log("version : " + version);

            Set<String> sources = new LinkedHashSet<>();
            if (ai.sourceDir != null) sources.add(ai.sourceDir);
            if (ai.publicSourceDir != null) sources.add(ai.publicSourceDir);
            if (ai.splitSourceDirs != null) sources.addAll(Arrays.asList(ai.splitSourceDirs));
            log("apk parts: " + sources.size());

            boolean shared = canWriteShared();
            File dir = null;
            if (shared) {
                dir = new File(Environment.getExternalStorageDirectory(),
                        "Download" + File.separator + "APKDump" + File.separator + safe(label) + "_" + pkg);
                if (!dir.exists() && !dir.mkdirs()) {
                    throw new IOException("could not create " + dir.getAbsolutePath());
                }
                log("folder  : " + dir.getAbsolutePath());
            } else {
                log("note    : no all-files access — writing apk parts to Downloads via MediaStore");
                log("note    : obb needs ALL FILES ACCESS to be copied");
            }

            long total = 0;
            StringBuilder manifest = new StringBuilder();
            manifest.append("package=").append(pkg).append('\n')
                    .append("label=").append(label).append('\n')
                    .append("version=").append(version).append('\n')
                    .append("dumped=").append(stamp()).append('\n');

            for (String path : sources) {
                File src = new File(path);
                String name = src.getName();
                if (shared) {
                    File dst = new File(dir, name);
                    long n = copyFile(src, dst);
                    total += n;
                    log("apk  -> " + dst.getName() + "  [" + human(n) + "]");
                    manifest.append("apk\t").append(name).append('\t').append(n).append('\n');
                } else {
                    String display = safe(label) + "-" + name;
                    Uri uri = insertDownload(display, "application/vnd.android.package-archive");
                    if (uri == null) throw new IOException("MediaStore insert failed for " + display);
                    InputStream in = new FileInputStream(src);
                    OutputStream out = getContentResolver().openOutputStream(uri);
                    if (out == null) throw new IOException("openOutputStream failed for " + display);
                    long n;
                    try {
                        n = copyStream(in, out);
                    } finally {
                        in.close();
                        out.close();
                    }
                    finishDownload(uri);
                    total += n;
                    log("apk  -> Downloads/" + display + "  [" + human(n) + "]");
                    manifest.append("apk\t").append(display).append('\t').append(n).append('\n');
                }
            }

            File obbDir = new File(Environment.getExternalStorageDirectory(),
                    "Android" + File.separator + "obb" + File.separator + pkg);
            if (obbDir.isDirectory()) {
                File[] obbs = obbDir.listFiles();
                if (obbs != null) {
                    for (File obb : obbs) {
                        if (!obb.isFile()) continue;
                        if (shared) {
                            File dst = new File(dir, obb.getName());
                            long n = copyFile(obb, dst);
                            total += n;
                            log("obb  -> " + dst.getName() + "  [" + human(n) + "]");
                            manifest.append("obb\t").append(obb.getName()).append('\t').append(n).append('\n');
                        } else {
                            log("obb  : skipped " + obb.getName() + " (all files access off)");
                        }
                    }
                }
            } else {
                log("obb  : none for this package");
            }

            if (shared) {
                FileOutputStream mf = new FileOutputStream(new File(dir, "manifest.txt"));
                try {
                    mf.write(manifest.toString().getBytes("UTF-8"));
                } finally {
                    mf.close();
                }
                log("manifest -> " + new File(dir, "manifest.txt").getAbsolutePath());
            }

            log("DONE. " + human(total) + " copied.");
        } catch (Exception e) {
            log("ERROR: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private Uri insertDownload(String display, String mime) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, display);
        v.put(MediaStore.Downloads.MIME_TYPE, mime);
        if (Build.VERSION.SDK_INT >= 29) {
            v.put(MediaStore.Downloads.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + File.separator + "APKDump");
        }
        v.put(MediaStore.Downloads.IS_PENDING, 1);
        return getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
    }

    private void finishDownload(Uri uri) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.IS_PENDING, 0);
        getContentResolver().update(uri, v, null, null);
    }

    private static long copyFile(File src, File dst) throws IOException {
        InputStream in = new FileInputStream(src);
        OutputStream out = new FileOutputStream(dst);
        try {
            return copyStream(in, out);
        } finally {
            in.close();
            out.close();
        }
    }

    private static long copyStream(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[65536];
        long total = 0;
        int read;
        while ((read = in.read(buf)) != -1) {
            out.write(buf, 0, read);
            total += read;
        }
        out.flush();
        return total;
    }

    private static String safe(String s) {
        return s.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String stamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    private static String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }
}
