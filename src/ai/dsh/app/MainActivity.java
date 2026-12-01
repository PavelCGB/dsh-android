package ai.dsh.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Menu;
import android.view.MenuItem;
import android.view.ViewGroup;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * One WebView pointed at the DSH web GUI running on the user's own machine,
 * wrapped in a Claude-flavoured chrome: warm background, terracotta accent,
 * an update button and immediate startup into the chat.
 */
public class MainActivity extends Activity {

    private static final int CHOOSE = 1;
    private static final int ITEM_UPDATE = 3;
    private static final int ITEM_ADDRESS = 4;
    private static final int ITEM_RELOAD = 5;

    private WebView web;
    private SharedPreferences prefs;
    private ValueCallback<Uri[]> pending;
    private Uri cameraUri;
    private String updateTag;
    private String updateUrl;
    private boolean errorDialogOpen;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        if (state != null) {
            String shot = state.getString("camera");
            if (shot != null) cameraUri = Uri.parse(shot);
        }

        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.claude_bg));
        setContentView(web);

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (!request.isForMainFrame()) return;
                toast("Нет связи с " + request.getUrl().getHost());
                showConnectError(request.getUrl().getHost());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = savedHost();
                if (host != null && host.equalsIgnoreCase(uri.getHost())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (ActivityNotFoundException ignored) {
                    // nothing can handle it; staying put is the right outcome
                }
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (pending != null) pending.onReceiveValue(null);
                pending = callback;
                startActivityForResult(chooser(params), CHOOSE);
                return true;
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                Uri origin = request.getOrigin();
                String host = savedHost();
                if (origin != null && host != null && host.equalsIgnoreCase(origin.getHost())) {
                    request.grant(request.getResources());
                } else {
                    request.deny();
                }
            }
        });

        if (state != null && web.restoreState(state) != null) {
            checkForUpdate(false);
            return;
        }
        web.loadUrl(currentUrl());
        checkForUpdate(false);
    }

    private String currentUrl() {
        String saved = prefs.getString("url", null);
        return saved != null ? saved : getString(R.string.default_url);
    }

    private String savedHost() {
        return Uri.parse(currentUrl()).getHost();
    }

    // --- update button ------------------------------------------------------

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException error) {
            return "0";
        }
    }

    private void checkForUpdate(boolean announce) {
        final String repo = getString(R.string.github_repo);
        new Thread(() -> {
            String tag = null;
            String apk = null;
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(
                        "https://api.github.com/repos/" + repo + "/releases/latest").openConnection();
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setRequestProperty("User-Agent", "dsh-android");
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                if (connection.getResponseCode() == 200) {
                    JSONObject json = new JSONObject(readAll(connection.getInputStream()));
                    tag = json.optString("tag_name", null);
                    JSONArray assets = json.optJSONArray("assets");
                    for (int i = 0; assets != null && i < assets.length(); i++) {
                        JSONObject asset = assets.optJSONObject(i);
                        if (asset == null) continue;
                        if (asset.optString("name", "").endsWith(".apk")) {
                            apk = asset.optString("browser_download_url", null);
                            break;
                        }
                    }
                }
            } catch (Exception ignored) {
                // offline or rate limited: the button stays as a manual check
            }
            final String tagResult = tag;
            final String apkResult = apk;
            runOnUiThread(() -> onUpdateResult(tagResult, apkResult, announce));
        }, "update-check").start();
    }

    private void onUpdateResult(String tag, String apk, boolean announce) {
        boolean newer = tag != null && apk != null && !tag.equalsIgnoreCase("v" + versionName());
        if (newer) {
            updateTag = tag;
            updateUrl = apk;
            toast("Доступно обновление " + tag);
        } else {
            updateTag = null;
            updateUrl = null;
            if (announce) toast(tag == null ? "Не удалось проверить обновления" : "У вас последняя версия");
        }
        invalidateOptionsMenu();
    }

    private void openUpdate() {
        if (updateUrl == null) {
            checkForUpdate(true);
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl)));
            toast("Скачайте APK и откройте его для установки");
        } catch (ActivityNotFoundException ignored) {
            toast("Нет браузера для загрузки");
        }
    }

    // A blank WebView with no way out is the one dead end this app can hit:
    // every main-frame failure offers the address dialog instead.
    private void showConnectError(String host) {
        if (errorDialogOpen || isFinishing()) return;
        errorDialogOpen = true;
        new AlertDialog.Builder(this)
                .setTitle("Нет связи")
                .setMessage("Адрес " + (host == null ? "" : host) + " не отвечает.\n\n"
                        + "На компьютере запусти serve.ps1 (или открой адрес своего сервера) "
                        + "и вставь напечатанный URL с токеном.")
                .setPositiveButton("Адрес", (dialog, which) -> {
                    errorDialogOpen = false;
                    askAddress();
                })
                .setNeutralButton("Повторить", (dialog, which) -> {
                    errorDialogOpen = false;
                    web.reload();
                })
                .setNegativeButton("Закрыть", (dialog, which) -> errorDialogOpen = false)
                .setOnCancelListener(dialog -> errorDialogOpen = false)
                .show();
    }

    // --- attachments --------------------------------------------------------

    private Intent chooser(WebChromeClient.FileChooserParams params) {
        String[] accept = params == null ? null : params.getAcceptTypes();
        String type = accept != null && accept.length > 0 && accept[0] != null && !accept[0].isEmpty()
                ? accept[0]
                : "*/*";
        Intent gallery = new Intent(Intent.ACTION_GET_CONTENT);
        gallery.setType(type);
        gallery.addCategory(Intent.CATEGORY_OPENABLE);
        if (params != null && params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
            gallery.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        }
        Intent chooser = new Intent(Intent.ACTION_CHOOSER);
        chooser.putExtra(Intent.EXTRA_INTENT, gallery);
        chooser.putExtra(Intent.EXTRA_TITLE, "Вложение");
        Intent camera = cameraIntent();
        if (camera != null) chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[] { camera });
        return chooser;
    }

    // MediaStore hands back a writable content:// URI, so the camera app needs
    // no storage permission and no FileProvider.
    private Intent cameraIntent() {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "dsh-" + System.currentTimeMillis() + ".jpg");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DSH");
        Uri target;
        try {
            target = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        } catch (RuntimeException error) {
            return null;
        }
        if (target == null) return null;
        cameraUri = target;
        Intent capture = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        capture.putExtra(MediaStore.EXTRA_OUTPUT, target);
        capture.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return capture;
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code != CHOOSE) {
            super.onActivityResult(code, result, data);
            return;
        }
        Uri shot = cameraUri;
        cameraUri = null;
        Uri[] uris = null;
        if (result == RESULT_OK) {
            ClipData clip = data == null ? null : data.getClipData();
            Uri picked = data == null ? null : data.getData();
            if (clip != null && clip.getItemCount() > 0) {
                uris = new Uri[clip.getItemCount()];
                for (int i = 0; i < uris.length; i++) uris[i] = clip.getItemAt(i).getUri();
                discard(shot);
            } else if (picked != null) {
                uris = new Uri[] { picked };
                discard(shot);
            } else if (shot != null) {
                uris = new Uri[] { shot };
            }
        } else {
            discard(shot);
        }
        if (pending != null) {
            pending.onReceiveValue(uris);
            pending = null;
        } else if (uris != null) {
            for (Uri uri : uris) discard(uri);
        }
    }

    private void discard(Uri uri) {
        if (uri == null) return;
        try {
            getContentResolver().delete(uri, null, null);
        } catch (RuntimeException ignored) {
            // an orphaned empty record is harmless
        }
    }

    // --- menu ---------------------------------------------------------------

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        String label = updateTag == null ? "Обновление" : "Обновить до " + updateTag;
        menu.add(0, ITEM_UPDATE, 0, label);
        menu.add(0, ITEM_ADDRESS, 1, "Адрес");
        menu.add(0, ITEM_RELOAD, 2, "Перезагрузить");
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case ITEM_UPDATE:
                openUpdate();
                return true;
            case ITEM_ADDRESS:
                askAddress();
                return true;
            case ITEM_RELOAD:
                web.reload();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    private void askAddress() {
        final EditText input = new EditText(this);
        String saved = currentUrl();
        input.setText(saved);
        input.setSelection(saved.length());
        input.setHint("https://dsh.example.com/?token=...");
        new AlertDialog.Builder(this)
                .setTitle("Адрес DSH")
                .setView(input)
                .setNeutralButton("Вставить", (dialog, which) -> {
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    ClipData clip = clipboard == null ? null : clipboard.getPrimaryClip();
                    if (clip == null || clip.getItemCount() == 0) return;
                    String url = clip.getItemAt(0).coerceToText(this).toString().trim();
                    if (url.isEmpty()) return;
                    if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://" + url;
                    prefs.edit().putString("url", url).apply();
                    web.loadUrl(url);
                })
                .setPositiveButton("Открыть", (dialog, which) -> {
                    String url = input.getText().toString().trim();
                    if (url.isEmpty()) return;
                    if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://" + url;
                    prefs.edit().putString("url", url).apply();
                    web.loadUrl(url);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void toast(String text) {
        runOnUiThread(() -> Toast.makeText(this, text, Toast.LENGTH_SHORT).show());
    }

    private static String readAll(InputStream stream) throws Exception {
        StringBuilder out = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) out.append(line);
        }
        return out.toString();
    }

    // --- lifecycle ----------------------------------------------------------

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (web != null) web.saveState(out);
        if (cameraUri != null) out.putString("camera", cameraUri.toString());
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (web != null) web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) {
            web.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (pending != null) {
            pending.onReceiveValue(null);
            pending = null;
        }
        if (web != null) {
            if (web.getParent() instanceof ViewGroup) ((ViewGroup) web.getParent()).removeView(web);
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
