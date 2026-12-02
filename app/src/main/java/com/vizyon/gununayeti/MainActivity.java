package com.vizyon.gununayeti;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    static final String REMOTE = "https://raw.githubusercontent.com/osmankirit-web/gunun-ayeti/main/app/src/main/assets/www/";
    static final String BASE = "file:///android_asset/www/";
    private WebView web;

    static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    // İçeriği internetten al; olmazsa son indirileni, o da yoksa uygulamadakini aç.
    private void loadContent() {
        lastLoad = System.currentTimeMillis();
        final File cache = new File(getFilesDir(), "index.html");
        new Thread(() -> {
            String html = null;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(REMOTE + "index.html?t=" + System.currentTimeMillis()).openConnection();
                c.setConnectTimeout(6000);
                c.setReadTimeout(10000);
                c.setUseCaches(false);
                if (c.getResponseCode() == 200) {
                    try (InputStream in = c.getInputStream()) { html = readAll(in); }
                    if (html.contains("<html")) {
                        try (FileOutputStream f = new FileOutputStream(cache)) { f.write(html.getBytes(StandardCharsets.UTF_8)); }
                    } else html = null;
                }
            } catch (Exception ignored) { }
            if (html == null && cache.exists()) {
                try (InputStream in = new FileInputStream(cache)) { html = readAll(in); } catch (Exception ignored) { }
            }
            final String page = html;
            runOnUiThread(() -> {
                if (page != null) web.loadDataWithBaseURL(BASE, page, "text/html", "utf-8", null);
                else web.loadUrl(BASE + "index.html");
            });
        }).start();
    }

    private long lastLoad = 0;

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null && System.currentTimeMillis() - lastLoad > 5 * 60 * 1000) loadContent();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        loadContent();
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    class Bridge {
        @JavascriptInterface
        public String readAsset(String path) {
            try (InputStream in = getAssets().open(path)) {
                return readAll(in);
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void setNotif(String json) {
            Reminder.prefs(MainActivity.this).edit().putString("notif", json).apply();
        }

        @JavascriptInterface
        public void setReminder(int hour, int minute) {
            Reminder.prefs(MainActivity.this).edit().putInt("hour", hour).putInt("minute", minute).apply();
            Reminder.schedule(MainActivity.this);
        }

        @JavascriptInterface
        public void reload() {
            runOnUiThread(() -> loadContent());
        }

        @JavascriptInterface
        public void openUrl(String url) {
            try {
                startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)));
            } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void copy(String text) {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("Günün Ayeti", text));
        }

        @JavascriptInterface
        public void share(String text) {
            android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(android.content.Intent.EXTRA_TEXT, text);
            android.content.Intent c = android.content.Intent.createChooser(i, "Paylaş");
            c.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(c);
        }

        @JavascriptInterface
        public void testNotif() {
            Reminder.show(MainActivity.this);
        }
    }
}
