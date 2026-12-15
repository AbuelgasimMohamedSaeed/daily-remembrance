package com.gasim.wird;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;

/**
 * أذكاري — a WebView shell around assets/index.html.
 *
 * The page is served from a private https address (like androidx WebViewAssetLoader), so a newer
 * index.html downloaded from GitHub can replace the bundled one without reinstalling the app.
 * Pictures and fonts always come from the APK.
 */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String BASE = "https://" + HOST + "/";
    private static final String REPO = "https://github.com/AbuelgasimMohamedSaeed/daily-remembrance/";
    private static final String RAW = "https://raw.githubusercontent.com/AbuelgasimMohamedSaeed/daily-remembrance/main/";
    private static final int BG = Color.rgb(9, 12, 11);
    private static final long CHECK_EVERY_MS = 30 * 60 * 1000L;

    private WebView web;
    private SharedPreferences prefs;
    private boolean clearHistoryNext = false;
    private long lastCheck = 0;
    private volatile boolean checking = false;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setBackgroundColor(BG);
        prefs = getSharedPreferences("wird", MODE_PRIVATE);

        web = new WebView(this);
        web.setBackgroundColor(BG);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        web.setWebViewClient(new LocalClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        web.loadUrl(BASE + "index.html");
        checkForPageUpdate();
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
        web.pauseTimers();          // no JavaScript runs while the app is in the background
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        web.resumeTimers();
        if (System.currentTimeMillis() - lastCheck > CHECK_EVERY_MS) checkForPageUpdate();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // Let the page close its menu / reader first; exit only from the home screen.
        web.evaluateJavascript("(window.onBack && onBack()) ? 1 : 0", new ValueCallback<String>() {
            public void onReceiveValue(String handled) {
                if (!"1".equals(handled)) MainActivity.super.onBackPressed();
            }
        });
    }

    /* ───────────── Serving the page and its files ───────────── */

    private class LocalClient extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            if (!HOST.equals(u.getHost())) return null;               // GitHub etc. go to the network
            String path = u.getPath() == null ? "" : u.getPath().replaceFirst("^/", "");
            if (path.isEmpty()) path = "index.html";
            try {
                InputStream in = ("index.html".equals(path) && useDownloadedPage())
                        ? new FileInputStream(downloadedPage())
                        : getAssets().open(path);
                return new WebResourceResponse(mime(path), "utf-8", in);
            } catch (IOException e) {
                return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", new HashMap<String, String>(), null);
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (clearHistoryNext) { clearHistoryNext = false; view.clearHistory(); }
        }
    }

    private static String mime(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".webp")) return "image/webp";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".woff2")) return "font/woff2";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".js")) return "application/javascript";
        if (path.endsWith(".css")) return "text/css";
        return "application/octet-stream";
    }

    /* ───────────── Page updates without reinstalling ───────────── */

    private File downloadedPage() { return new File(new File(getFilesDir(), "web"), "index.html"); }

    private int bundledWebVersion() {
        try { return new JSONObject(read(getAssets().open("live.json"))).getInt("web"); }
        catch (Exception e) { return 0; }
    }

    private boolean useDownloadedPage() {
        return downloadedPage().exists() && prefs.getInt("webVersion", 0) > bundledWebVersion();
    }

    private int currentWebVersion() {
        return useDownloadedPage() ? prefs.getInt("webVersion", 0) : bundledWebVersion();
    }

    /** Looks at live.json on GitHub; downloads a newer index.html if this APK can run it. */
    private void checkForPageUpdate() {
        if (checking) return;
        checking = true;
        lastCheck = System.currentTimeMillis();
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject live = new JSONObject(download(RAW + "live.json?t=" + System.currentTimeMillis()));
                    int webVersion = live.getInt("web"), minApk = live.optInt("minApk", 0);
                    if (webVersion <= currentWebVersion() || appVersionCode() < minApk) return;
                    String html = download(RAW + "assets/index.html?t=" + System.currentTimeMillis());
                    if (!html.contains("<!-- adhkari-web -->") || !html.contains("var WEB_VERSION = " + webVersion + ";")) return;
                    File dir = downloadedPage().getParentFile();
                    if (!dir.exists() && !dir.mkdirs()) return;
                    File tmp = new File(dir, "index.html.tmp");
                    FileOutputStream out = new FileOutputStream(tmp);
                    out.write(html.getBytes("UTF-8"));
                    out.close();
                    if (!tmp.renameTo(downloadedPage())) return;
                    prefs.edit().putInt("webVersion", webVersion).apply();
                    runOnUiThread(new Runnable() {
                        public void run() { web.evaluateJavascript("window.onWebUpdate && onWebUpdate()", null); }
                    });
                } catch (Exception ignored) {
                    // offline or GitHub unreachable: try again next time
                } finally {
                    checking = false;
                }
            }
        }).start();
    }

    private static String download(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setUseCaches(false);
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            return read(c.getInputStream());
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    private int appVersionCode() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; }
        catch (Exception e) { return 0; }
    }

    /* ───────────── What the page can ask the app ───────────── */

    class Bridge {
        @JavascriptInterface
        public String get(String key) { return prefs.getString(key, null); }

        @JavascriptInterface
        public void set(String key, String value) { prefs.edit().putString(key, value).apply(); }

        @JavascriptInterface
        public int version() { return appVersionCode(); }

        @JavascriptInterface
        public String versionName() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
            catch (Exception e) { return ""; }
        }

        /** Opens a new APK from this app's own GitHub releases in the browser, which installs it. */
        @JavascriptInterface
        public void openUrl(String url) {
            if (url != null && url.startsWith(REPO)) startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        }

        @JavascriptInterface
        public void checkWeb() { checkForPageUpdate(); }

        /** Loads the newly downloaded page (called by the page when the reader is closed). */
        @JavascriptInterface
        public void reload() {
            runOnUiThread(new Runnable() {
                public void run() {
                    clearHistoryNext = true;
                    // A new query string forces a real reload (a "#" change alone would not).
                    web.loadUrl(BASE + "index.html?u=" + System.currentTimeMillis() + "#updated");
                }
            });
        }

        @JavascriptInterface
        public void keepOn(final boolean on) {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            });
        }
    }
}
