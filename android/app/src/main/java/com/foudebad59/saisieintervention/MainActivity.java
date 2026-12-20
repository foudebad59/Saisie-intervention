package com.foudebad59.saisieintervention;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQUEST_FILE_CHOOSER = 1001;
    private static final int REQUEST_SAVE_AS = 1002;

    private WebView webView;
    private ValueCallback<Uri[]> fileChooserCallback;
    private Uri cameraImageUri;
    private File pendingSaveAsFile;
    private String pendingSaveAsName;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureWindow();

        webView = new WebView(this);
        webView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setGeolocationEnabled(false);
        WebView.setWebContentsDebuggingEnabled(false);

        webView.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(
                    insets.getSystemWindowInsetLeft(),
                    insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom()
            );
            return insets;
        });
        webView.addJavascriptInterface(new SaisieBridge(), "SaisieBridge");
        webView.setWebChromeClient(new FileChooserChromeClient());
        webView.setWebViewClient(new LocalWebViewClient());
        webView.loadUrl("file:///android_asset/index.html");
    }

    private void configureWindow() {
        int barColor = Color.rgb(30, 41, 59);
        getWindow().setStatusBarColor(barColor);
        getWindow().setNavigationBarColor(barColor);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            );
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("SaisieBridge");
            webView.destroy();
        }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_SAVE_AS) {
            handleSaveAsResult(resultCode, data);
        } else if (requestCode == REQUEST_FILE_CHOOSER) {
            handleFileChooserResult(resultCode, data);
        }
    }

    private Intent createChooserIntent(WebChromeClient.FileChooserParams params) throws IOException {
        if (params.isCaptureEnabled() && acceptsImages(params.getAcceptTypes())) {
            Intent gallery = new Intent(Intent.ACTION_GET_CONTENT);
            gallery.addCategory(Intent.CATEGORY_OPENABLE);
            gallery.setType("image/*");
            if (params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                gallery.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            }

            Intent chooser = Intent.createChooser(gallery, "Choisir une image");
            Intent camera = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            if (camera.resolveActivity(getPackageManager()) != null) {
                cameraImageUri = createCameraImageUri();
                camera.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
                camera.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{camera});
            }
            return chooser;
        }

        Intent intent = params.createIntent();
        if (intent == null) {
            intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("*/*");
        }
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        return Intent.createChooser(intent, "Choisir un fichier");
    }

    private boolean acceptsImages(String[] acceptTypes) {
        if (acceptTypes == null || acceptTypes.length == 0) {
            return false;
        }
        for (String type : acceptTypes) {
            if (type != null && (type.equals("*/*") || type.startsWith("image/"))) {
                return true;
            }
        }
        return false;
    }

    private Uri createCameraImageUri() throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME,
                "saisie-" + System.currentTimeMillis() + ".jpg");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        values.put(MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/SaisieIntervention/");
        Uri uri = getContentResolver().insert(
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                values
        );
        if (uri == null) {
            throw new IOException("Impossible de créer le fichier photo");
        }
        return uri;
    }

    private void handleFileChooserResult(int resultCode, Intent data) {
        Uri[] results = null;
        if (resultCode == RESULT_OK) {
            if (data != null && data.getClipData() != null) {
                ClipData clipData = data.getClipData();
                results = new Uri[clipData.getItemCount()];
                for (int i = 0; i < clipData.getItemCount(); i++) {
                    results[i] = clipData.getItemAt(i).getUri();
                }
            } else if (data != null && data.getData() != null) {
                results = new Uri[]{data.getData()};
            } else if (cameraImageUri != null) {
                results = new Uri[]{cameraImageUri};
            }
        }

        if (cameraImageUri != null && !containsUri(results, cameraImageUri)) {
            getContentResolver().delete(cameraImageUri, null, null);
        }
        cameraImageUri = null;

        if (fileChooserCallback != null) {
            fileChooserCallback.onReceiveValue(results);
            fileChooserCallback = null;
        }
    }

    private boolean containsUri(Uri[] uris, Uri expected) {
        if (uris == null) {
            return false;
        }
        for (Uri uri : uris) {
            if (expected.equals(uri)) {
                return true;
            }
        }
        return false;
    }

    private void handleSaveAsResult(int resultCode, Intent data) {
        File temp = pendingSaveAsFile;
        String name = pendingSaveAsName;
        pendingSaveAsFile = null;
        pendingSaveAsName = null;

        if (resultCode == RESULT_OK && data != null && data.getData() != null && temp != null) {
            try (InputStream input = new FileInputStream(temp);
                 OutputStream output = getContentResolver().openOutputStream(data.getData(), "wt")) {
                if (output == null) {
                    throw new IOException("Destination indisponible");
                }
                copy(input, output);
                showToast("Enregistré : " + name);
            } catch (Exception e) {
                showToast("Erreur export : " + errorText(e));
            }
        } else if (temp != null) {
            showToast("Enregistrement annulé");
        }

        if (temp != null) {
            temp.delete();
        }
    }

    private void launchSaveAs(File temp, String name) {
        pendingSaveAsFile = temp;
        pendingSaveAsName = safeName(name);

        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mimeType(name));
        intent.putExtra(Intent.EXTRA_TITLE, safeName(name));
        try {
            startActivityForResult(intent, REQUEST_SAVE_AS);
        } catch (Exception e) {
            pendingSaveAsFile = null;
            pendingSaveAsName = null;
            temp.delete();
            showToast("Erreur export : " + errorText(e));
        }
    }

    private File writeTempFile(String base64) throws IOException {
        File directory = new File(getCacheDir(), "exports");
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Dossier temporaire indisponible");
        }
        File temp = File.createTempFile("export-", ".tmp", directory);
        try (OutputStream output = new FileOutputStream(temp)) {
            output.write(Base64.decode(base64, Base64.DEFAULT));
        } catch (IOException | RuntimeException e) {
            temp.delete();
            throw e;
        }
        return temp;
    }

    private void saveToDownloads(String name, String base64, String folder) {
        Uri uri = null;
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName(name));
            values.put(MediaStore.MediaColumns.MIME_TYPE, mimeType(name));
            String relativePath = Environment.DIRECTORY_DOWNLOADS;
            String safeFolder = safeFolder(folder);
            if (!safeFolder.isEmpty()) {
                relativePath += "/" + safeFolder;
            }
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath + "/");
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);

            uri = getContentResolver().insert(
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                    values
            );
            if (uri == null) {
                throw new IOException("Destination indisponible");
            }

            try (InputStream input = new ByteArrayInputStream(Base64.decode(base64, Base64.DEFAULT));
                 OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) {
                    throw new IOException("Impossible d’ouvrir le fichier");
                }
                copy(input, output);
            }

            ContentValues ready = new ContentValues();
            ready.put(MediaStore.MediaColumns.IS_PENDING, 0);
            getContentResolver().update(uri, ready, null, null);
            showToast("Enregistré : " + safeName(name));
        } catch (Exception e) {
            if (uri != null) {
                getContentResolver().delete(uri, null, null);
            }
            showToast("Erreur export : " + errorText(e));
        }
    }

    private void showToast(String message) {
        String text = message == null ? "" : message;
        runOnUiThread(() -> Toast.makeText(MainActivity.this, text, Toast.LENGTH_LONG).show());
    }

    private static void copy(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[32768];
        int count;
        while ((count = input.read(buffer)) != -1) {
            output.write(buffer, 0, count);
        }
        output.flush();
    }

    private static String errorText(Exception error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty()
                ? error.getClass().getSimpleName()
                : message;
    }

    static String safeName(String name) {
        String value = name == null ? "export" : name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (value.isEmpty() || value.equals(".") || value.equals("..")) {
            value = "export";
        }
        return value.length() > 120 ? value.substring(0, 120) : value;
    }

    static String safeFolder(String folder) {
        String value = folder == null ? "" : folder.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        value = value.replace("..", "_");
        while (value.startsWith(".")) {
            value = value.substring(1);
        }
        if (value.length() > 80) {
            value = value.substring(0, 80).trim();
        }
        return value;
    }

    static String mimeType(String name) {
        String value = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (value.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        if (value.endsWith(".xlsx")) {
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        }
        if (value.endsWith(".csv")) {
            return "text/csv";
        }
        if (value.endsWith(".zip")) {
            return "application/zip";
        }
        if (value.endsWith(".json")) {
            return "application/json";
        }
        if (value.endsWith(".jpg") || value.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (value.endsWith(".png")) {
            return "image/png";
        }
        if (value.endsWith(".html")) {
            return "text/html";
        }
        return "application/octet-stream";
    }

    private final class SaisieBridge {
        @JavascriptInterface
        public void save(String name, String base64) {
            saveToDownloads(name, base64, "");
        }

        @JavascriptInterface
        public void saveIn(String name, String base64, String folder) {
            saveToDownloads(name, base64, folder);
        }

        @JavascriptInterface
        public void saveAs(String name, String base64) {
            try {
                File temp = writeTempFile(base64);
                runOnUiThread(() -> launchSaveAs(temp, name));
            } catch (Exception e) {
                showToast("Erreur export : " + errorText(e));
            }
        }

        @JavascriptInterface
        public void toast(String message) {
            showToast(message);
        }
    }

    private final class FileChooserChromeClient extends WebChromeClient {
        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                         FileChooserParams params) {
            if (fileChooserCallback != null) {
                fileChooserCallback.onReceiveValue(null);
            }
            fileChooserCallback = callback;
            cameraImageUri = null;
            try {
                startActivityForResult(createChooserIntent(params), REQUEST_FILE_CHOOSER);
            } catch (Exception e) {
                fileChooserCallback.onReceiveValue(null);
                fileChooserCallback = null;
                showToast("Sélection impossible : " + errorText(e));
            }
            return true;
        }
    }

    private final class LocalWebViewClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (ActivityNotFoundException e) {
                    showToast("Aucun navigateur disponible");
                }
                return true;
            }
            return false;
        }
    }
}
