package de.pizzakatze.app;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;

/**
 * pizza_katze: the whole app is assets/www/index.html in a full-screen WebView.
 * Java only adds what a web page can't do on its own:
 *  - a beats folder and a songs folder (each picked once) where .json files are saved, listed,
 *    loaded and deleted; every folder call names its kind: "beats" or "songs"
 *  - opening any .json file with the Android file picker
 *  - keeping playback going in the background / with the screen off (PlaybackService)
 *  - back button closes dialogs first
 */
public class MainActivity extends Activity {

    private static final int REQ_OPEN = 1;
    private static final int REQ_FOLDER = 3;
    private static final int REQ_NOTIFY = 4;
    private static final int MAX_FILE = 1024 * 1024;

    private WebView web;
    private ValueCallback<Uri[]> openCallback;
    private SharedPreferences prefs;
    private String pendingKind = "beats"; // which folder the open folder picker is for

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("pizza_katze", MODE_PRIVATE);

        web = new WebView(this);
        web.setBackgroundColor(0xFF17100A);
        setContentView(web);
        hideSystemBars();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        if (Build.VERSION.SDK_INT >= 26) {
            // keep the page's process at full priority while the app is not visible
            web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
        }

        web.addJavascriptInterface(new Bridge(), "Android");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (openCallback != null) openCallback.onReceiveValue(null);
                openCallback = callback;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
                try {
                    startActivityForResult(i, REQ_OPEN);
                } catch (ActivityNotFoundException e) {
                    openCallback = null;
                    return false;
                }
                return true;
            }
        });

        if (savedInstanceState == null) {
            web.loadUrl("file:///android_asset/www/index.html");
        } else {
            web.restoreState(savedInstanceState);
        }
    }

    // ---------------------------------------------------------------- beats folder

    /** settings key per kind; beats keep the key older versions used */
    private static String key(String kind) {
        return "songs".equals(kind) ? "folder_songs" : "folder";
    }

    private Uri folder(String kind) {
        String s = prefs.getString(key(kind), null);
        if (s == null) return null;
        Uri u = Uri.parse(s);
        for (UriPermission p : getContentResolver().getPersistedUriPermissions()) {
            if (p.getUri().equals(u) && p.isWritePermission()) return u;
        }
        return null;
    }

    private Uri folderDoc(Uri tree) {
        return DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
    }

    /**
     * .json files directly in the folder: {uri, file}.
     * Each file name only once: some folders (e.g. Downloads) report the same file twice.
     */
    private JSONArray children(Uri tree, boolean withText) throws Exception {
        JSONArray out = new JSONArray();
        HashSet<String> seen = new HashSet<>();
        Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
        try (Cursor c = getContentResolver().query(kids,
                new String[]{Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE},
                null, null, null)) {
            if (c == null) return out;
            while (c.moveToNext()) {
                String id = c.getString(0), name = c.getString(1), mime = c.getString(2);
                if (name == null || Document.MIME_TYPE_DIR.equals(mime)) continue;
                String key = name.toLowerCase(Locale.ROOT);
                if (!key.endsWith(".json") || !seen.add(key)) continue;
                Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, id);
                JSONObject o = new JSONObject();
                o.put("uri", doc.toString());
                o.put("file", name);
                if (withText) o.put("text", read(doc));
                out.put(o);
            }
        }
        return out;
    }

    private String read(Uri doc) {
        try (InputStream in = getContentResolver().openInputStream(doc)) {
            if (in == null) return "";
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n, total = 0;
            while ((n = in.read(b)) > 0 && total < MAX_FILE) {
                buf.write(b, 0, n);
                total += n;
            }
            return new String(buf.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    /** Called from the page as window.Android.* */
    private class Bridge {

        @JavascriptInterface
        public void pickFolder(String kind) {
            pendingKind = kind;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try {
                    startActivityForResult(i, REQ_FOLDER);
                } catch (ActivityNotFoundException e) {
                    js("window.pkFolder&&window.pkFolder(false)");
                }
            });
        }

        @JavascriptInterface
        public String folderName(String kind) {
            Uri tree = folder(kind);
            if (tree == null) return "";
            try (Cursor c = getContentResolver().query(folderDoc(tree),
                    new String[]{Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
                if (c != null && c.moveToFirst()) return c.getString(0);
            } catch (Exception ignored) {
            }
            return "";
        }

        /** "null" when no folder is picked, otherwise [{uri, file, text}] */
        @JavascriptInterface
        public String listBeats(String kind) {
            Uri tree = folder(kind);
            if (tree == null) return "null";
            try {
                return children(tree, true).toString();
            } catch (Exception e) {
                return "[]";
            }
        }

        /** "ok", "nofolder" or "error". Overwrites a file with the same name. */
        @JavascriptInterface
        public String writeBeat(String filename, String data, String kind) {
            Uri tree = folder(kind);
            if (tree == null) return "nofolder";
            try {
                ContentResolver cr = getContentResolver();
                Uri target = null;
                JSONArray kids = children(tree, false);
                for (int i = 0; i < kids.length(); i++) {
                    JSONObject k = kids.getJSONObject(i);
                    if (filename.equalsIgnoreCase(k.getString("file"))) {
                        target = Uri.parse(k.getString("uri"));
                        break;
                    }
                }
                if (target == null) {
                    // octet-stream: the folder keeps the name exactly as given (no extra extension)
                    target = DocumentsContract.createDocument(cr, folderDoc(tree), "application/octet-stream", filename);
                }
                if (target == null) return "error";
                try (OutputStream out = cr.openOutputStream(target, "wt")) {
                    if (out == null) return "error";
                    out.write(data.getBytes(StandardCharsets.UTF_8));
                }
                return "ok";
            } catch (Exception e) {
                return "error";
            }
        }

        /** Only deletes files inside the beats folder. */
        @JavascriptInterface
        public String deleteBeat(String uri, String kind) {
            Uri tree = folder(kind);
            if (tree == null || uri == null) return "error";
            if (!uri.startsWith(tree.toString() + "/document/")) return "error";
            try {
                return DocumentsContract.deleteDocument(getContentResolver(), Uri.parse(uri)) ? "ok" : "error";
            } catch (Exception e) {
                return "error";
            }
        }

        @JavascriptInterface
        public void setPlaying(boolean on) {
            runOnUiThread(() -> {
                Intent svc = new Intent(MainActivity.this, PlaybackService.class);
                if (on) {
                    askNotificationsOnce();
                    try {
                        if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
                        else startService(svc);
                    } catch (Exception ignored) {
                        // playback still works while the app is open
                    }
                } else {
                    stopService(svc);
                }
            });
        }
    }

    private void askNotificationsOnce() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        if (prefs.getBoolean("askedNotify", false)) return;
        prefs.edit().putBoolean("askedNotify", true).apply();
        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_OPEN) {
            if (openCallback != null) {
                Uri[] result = null;
                if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                    result = new Uri[]{data.getData()};
                }
                openCallback.onReceiveValue(result);
                openCallback = null;
            }
            return;
        }
        if (requestCode == REQ_FOLDER) {
            boolean ok = false;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                Uri tree = data.getData();
                try {
                    getContentResolver().takePersistableUriPermission(tree,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    prefs.edit().putString(key(pendingKind), tree.toString()).apply();
                    ok = true;
                } catch (Exception ignored) {
                }
            }
            js("window.pkFolder&&window.pkFolder(" + ok + ")");
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void js(String code) {
        web.evaluateJavascript(code, null);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        web.evaluateJavascript("!!(window.pkBack&&window.pkBack())", value -> {
            if (!"true".equals(value)) finish();
        });
    }

    // no onPause handling on purpose: the beat keeps playing in the background

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        hideSystemBars();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    protected void onDestroy() {
        stopService(new Intent(this, PlaybackService.class));
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
