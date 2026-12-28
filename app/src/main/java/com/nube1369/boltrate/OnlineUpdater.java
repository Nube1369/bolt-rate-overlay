package com.nube1369.boltrate;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class OnlineUpdater {

    public static class RemoteVersionInfo {
        public final int versionCode;
        public final String versionName;
        public final String apkUrl;
        public final String releaseNotes;

        public RemoteVersionInfo(int versionCode, String versionName, String apkUrl, String releaseNotes) {
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.apkUrl = apkUrl;
            this.releaseNotes = releaseNotes;
        }
    }

    public interface ConfigCallback {
        void onResult(RemoteConfig config);
    }

    public interface VersionCallback {
        void onResult(RemoteVersionInfo info, String error);
    }

    public interface DownloadCallback {
        void onProgress(String message);
        void onError(String error);
    }

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private OnlineUpdater() {}

    public static void fetchRemoteConfigAsync(final Context context, final ConfigCallback callback) {
        final Context appContext = context.getApplicationContext();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                RemoteConfig parsed = null;
                try {
                    String raw = httpGetString(AppConfig.CONFIG_URL);
                    parsed = RemoteConfig.fromJson(raw);
                    new AppPrefs(appContext).saveRemoteConfigJson(raw);
                } catch (Exception ignored) {
                }
                final RemoteConfig result = parsed;
                if (callback != null) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onResult(result);
                        }
                    });
                }
            }
        });
    }

    public static void checkVersionAsync(final VersionCallback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String raw = httpGetString(AppConfig.VERSION_URL);
                    JSONObject obj = new JSONObject(raw);
                    final RemoteVersionInfo info = new RemoteVersionInfo(
                            obj.optInt("versionCode", 1),
                            obj.optString("versionName", "1.0.0"),
                            obj.optString("apkUrl", ""),
                            obj.optString("releaseNotes", "")
                    );
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onResult(info, null);
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onResult(null, e.getMessage() != null ? e.getMessage() : "เชื่อมต่อไม่ได้");
                        }
                    });
                }
            }
        });
    }

    public static void downloadAndInstallApk(
            final Context context,
            final String apkUrl,
            final DownloadCallback callback
    ) {
        final Context appContext = context.getApplicationContext();
        executor.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    postProgress(callback, "กำลังดาวน์โหลดไฟล์อัพเดท...");
                    File apkFile = ApkFileProvider.getUpdateApkFile(appContext);

                    conn = (HttpURLConnection) new URL(apkUrl).openConnection();
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(30000);
                    conn.setInstanceFollowRedirects(true);
                    conn.connect();

                    int code = conn.getResponseCode();
                    if (code < 200 || code >= 300) {
                        throw new IllegalStateException("HTTP " + code);
                    }

                    try (InputStream in = conn.getInputStream();
                         FileOutputStream out = new FileOutputStream(apkFile)) {
                        byte[] buf = new byte[8192];
                        int read;
                        while ((read = in.read(buf)) != -1) {
                            out.write(buf, 0, read);
                        }
                    }

                    final Uri uri = ApkFileProvider.getUpdateApkUri();
                    final Intent installIntent = new Intent(Intent.ACTION_VIEW);
                    installIntent.setDataAndType(uri, "application/vnd.android.package-archive");
                    installIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onProgress("ดาวน์โหลดเสร็จสิ้น กำลังเปิดหน้าติดตั้ง...");
                            appContext.startActivity(installIntent);
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError("ดาวน์โหลดไม่สำเร็จ: " + (e.getMessage() != null ? e.getMessage() : "error"));
                        }
                    });
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        });
    }

    private static void postProgress(final DownloadCallback cb, final String msg) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                cb.onProgress(msg);
            }
        });
    }

    private static String httpGetString(String urlString) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlString).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);
        conn.setUseCaches(false);
        conn.setRequestProperty("Cache-Control", "no-cache");
        try {
            conn.connect();
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
            }
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }
}
