package it.labelbridge.android;

import android.annotation.SuppressLint;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.net.http.SslError;
import android.os.*;
import android.print.PrintManager;
import android.print.PrintAttributes;
import android.view.*;
import android.webkit.*;
import android.webkit.CookieManager;
import android.widget.*;
import androidx.core.content.FileProvider;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import com.google.gson.*;
import local.wlcs.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class BrowserActivity extends ComponentActivity {
    private AppRuntime runtime;
    private FrameLayout content;
    private TextView title;
    private Button overflow;
    private AlertDialog documentDialog;
    private String script;
    private final List<WebView> views = new ArrayList<>();
    private final Set<WebView> pagePrintRequests = new HashSet<>();
    private ValueCallback<Uri[]> fileCallback;
    private final Gson gson = new Gson();
    private boolean destroyed;
    private final List<File> documents = new ArrayList<>();
    private WebView current() { return views.get(views.size() - 1); }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); runtime = ((BridgeApplication) getApplication()).runtime();
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { goBack(); }
        });
        try {
            runtime.settings.get();
            try (InputStream input = getAssets().open("wlcs-bridge.js"); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                MainActivity.copy(input, output); script = new String(output.toByteArray(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) { Toast.makeText(this, "Configura la Zebra prima di aprire GLS", Toast.LENGTH_LONG).show(); finish(); return; }
        LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); layout.setBackgroundColor(Color.WHITE);
        LinearLayout bar = new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); layout.addView(bar);
        toolbar(bar, "‹", this::goBack);
        title = new TextView(this); title.setText("GLS WebLabeling"); title.setTextSize(15); title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        toolbar(bar, "↻", () -> current().reload());
        overflow = toolbar(bar, "⋮", this::showMenu);
        overflow.setContentDescription("Menu GLS e documenti A4");
        Button exit = new Button(this); exit.setText("Esci"); exit.setAllCaps(false);
        exit.setContentDescription("Esci dall'app senza percorrere la cronologia GLS");
        exit.setOnClickListener(v -> finishAffinity());
        bar.addView(exit, new LinearLayout.LayoutParams(-2, Math.round(48 * getResources().getDisplayMetrics().density)));
        content = new FrameLayout(this); layout.addView(content, new LinearLayout.LayoutParams(-1, 0, 1)); SystemBars.setContent(this, layout);
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            new AlertDialog.Builder(this).setTitle("Aggiorna Android System WebView")
                    .setMessage("Il browser del tablet deve supportare l'integrazione di stampa. Aggiorna Android System WebView e riapri LabelBridge.")
                    .setPositiveButton("Chiudi", (d, w) -> finish()).setCancelable(false).show(); return;
        }
        try { startForegroundService(new Intent(this, BridgeService.class)); }
        catch (Exception e) { runtime.event("Avvio del servizio da verificare · " + e.getClass().getSimpleName()); }
        WebView main = createView(); main.loadUrl("https://weblabeling.gls-italy.com/");
        runtime.background.execute(() -> {
            File[] cached = new File(getCacheDir(), "exports").listFiles((dir, name) -> name.endsWith(".pdf"));
            if (cached == null) return;
            Arrays.sort(cached, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            List<File> recent = new ArrayList<>();
            for (File file : cached) if (recent.size() < 30) recent.add(file);
            runOnUiThread(() -> { if (!destroyed) for (File file : recent) if (!documents.contains(file)) documents.add(file); });
        });
    }
    @SuppressLint("SetJavaScriptEnabled") private WebView createView() {
        WebView view = new WebView(this); views.add(view); content.addView(view, new FrameLayout.LayoutParams(-1, -1));
        WebSettings settings = view.getSettings(); settings.setJavaScriptEnabled(true); settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false); settings.setAllowContentAccess(false); settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true); settings.setBuiltInZoomControls(true); settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true); settings.setLoadWithOverviewMode(true); settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        String base = settings.getUserAgentString(); java.util.regex.Matcher version = java.util.regex.Pattern.compile("Chrome/([0-9.]+)").matcher(base);
        String chrome = version.find() ? version.group(1) : "130.0.0.0";
        settings.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chrome + " Safari/537.36");
        CookieManager.getInstance().setAcceptCookie(true); CookieManager.getInstance().setAcceptThirdPartyCookies(view, true);
        WebViewCompat.addDocumentStartJavaScript(view, script, Collections.singleton(OriginPolicy.GLS));
        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView web, WebResourceRequest request) {
                Uri uri = request.getUrl(); String scheme = uri.getScheme();
                if ("blob".equalsIgnoreCase(scheme) || uri.toString().startsWith("data:application/pdf")) {
                    captureDownload(web, uri.toString()); return true;
                }
                if ("https".equalsIgnoreCase(scheme)) return false;
                if ("about".equalsIgnoreCase(scheme)) return false;
                if (OriginPolicy.isLocalApi(uri.toString())) return true;
                if (request.isForMainFrame()) Toast.makeText(BrowserActivity.this, "Apri collegamenti HTTPS nel portale", Toast.LENGTH_SHORT).show();
                return true;
            }
            @Override public void onPageFinished(WebView web, String url) { CookieManager.getInstance().flush(); }
            @Override public void onReceivedSslError(WebView web, SslErrorHandler handler, SslError error) {
                handler.cancel(); runtime.event("Connessione HTTPS del sito non valida");
                Toast.makeText(BrowserActivity.this, "Certificato del sito non valido: connessione interrotta", Toast.LENGTH_LONG).show();
            }
            @Override public void onReceivedError(WebView web, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) Toast.makeText(BrowserActivity.this, "Pagina non raggiungibile. Controlla la connessione e ricarica.", Toast.LENGTH_LONG).show();
            }
        });
        view.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsPrompt(WebView web, String source, String message, String defaultValue, JsPromptResult result) {
                if (message == null || !message.startsWith("LABELBRIDGE_V1:")) return super.onJsPrompt(web, source, message, defaultValue, result);
                JsonObject answer = new JsonObject();
                try {
                    if (!OriginPolicy.isGls(source)) throw new IllegalArgumentException("Origine non autorizzata");
                    if (message.length() > BridgeApi.MAX_BODY * 3L + 65536) throw new IllegalArgumentException("Richiesta troppo grande");
                    JsonObject request = JsonParser.parseString(message.substring(15)).getAsJsonObject();
                    if (request.has("action")) {
                        String action = request.get("action").getAsString();
                        if (action.equals("printPage")) {
                            // Some sites call print(); close() in succession. Keep the popup
                            // alive while Android generates the document.
                            pagePrintRequests.add(web);
                            web.post(() -> { if (!destroyed) confirmPagePrint(web); });
                        } else if (action.equals("pdf")) {
                            byte[] bytes = decodePdf(request.get("data").getAsString());
                            savePdf(bytes);
                        } else if (action.equals("downloadError")) {
                            web.post(() -> Toast.makeText(BrowserActivity.this,
                                    "PDF non acquisito. Rigenera la distinta dal sito GLS.", Toast.LENGTH_LONG).show());
                        } else throw new IllegalArgumentException("Azione non supportata");
                        result.confirm("{}"); return true;
                    }
                    String url = request.get("url").getAsString();
                    if (!OriginPolicy.isLocalApi(url)) throw new IllegalArgumentException("Destinazione locale non valida");
                    URI uri = URI.create(url);
                    String method = request.get("method").getAsString(), body = request.get("body").getAsString();
                    String path = OriginPolicy.normalizePath(uri.getPath());
                    ApiResponse response;
                    if (path.equals("/printpdf") && method.equals("POST")) {
                        A4PrintRequest pdfRequest = A4PrintRequest.parse(body);
                        for (byte[] pdf : pdfRequest.documents) savePdf(pdf, pdfRequest.openAndroidPrint);
                        response = new ApiResponse(200, "application/json; charset=utf-8", "\"\"");
                    } else {
                        response = runtime.api.handle(method, path, body);
                        // GLS can save a PDF through WLCS instead of starting a browser download.
                        if (path.equals("/writefile") && response.status == 200) {
                            byte[] bytes = Base64.getDecoder().decode(BridgeApi.required(BridgeApi.parse(body), "FileContent"));
                            if (A4PdfAdapter.isPdf(bytes)) savePdf(bytes);
                        }
                    }
                    answer.addProperty("status", response.status); answer.addProperty("contentType", response.contentType); answer.addProperty("body", response.body);
                } catch (Exception e) { answer.addProperty("bridgeError", e.getMessage() == null ? "Richiesta non valida" : e.getMessage()); }
                result.confirm(gson.toJson(answer)); return true;
            }
            @Override public void onProgressChanged(WebView web, int progress) { title.setText(progress < 100 ? "GLS · " + progress + "%" : "GLS WebLabeling"); }
            @Override public boolean onCreateWindow(WebView web, boolean dialog, boolean userGesture, Message result) {
                if (views.size() >= 4) return false;
                WebView popup = createView(); WebView.WebViewTransport transport = (WebView.WebViewTransport) result.obj;
                transport.setWebView(popup); result.sendToTarget(); return true;
            }
            @Override public void onCloseWindow(WebView window) { if (!pagePrintRequests.contains(window)) closePopup(window); }
            @Override public boolean onShowFileChooser(WebView web, ValueCallback<Uri[]> callback, FileChooserParams parameters) {
                if (fileCallback != null) fileCallback.onReceiveValue(null); fileCallback = callback;
                try { startActivityForResult(parameters.createIntent(), 40); }
                catch (Exception e) { fileCallback.onReceiveValue(null); fileCallback = null; }
                return true;
            }
        });
        view.setDownloadListener((url, agent, disposition, type, length) -> {
            if (url.startsWith("blob:") || url.startsWith("data:application/pdf")) captureDownload(view, url);
            else download(url, disposition, type, agent);
        });
        return view;
    }
    private void download(String url, String disposition, String type, String agent) {
        if (!OriginPolicy.isGls(url)) { Toast.makeText(this, "Download disponibile solo dal portale GLS", Toast.LENGTH_LONG).show(); return; }
        Toast.makeText(this, "Download in corso…", Toast.LENGTH_SHORT).show();
        // Read the cookie only on the UI thread and send it solely to the validated GLS origin.
        String cookie = CookieManager.getInstance().getCookie(url);
        runtime.background.execute(() -> {
            try {
                String target = url; byte[] bytes = null;
                for (int redirects = 0; redirects < 6; redirects++) {
                    if (!OriginPolicy.isGls(target)) throw new IOException("Reindirizzamento fuori dal portale");
                    HttpURLConnection connection = (HttpURLConnection) new URL(target).openConnection();
                    connection.setInstanceFollowRedirects(false); connection.setConnectTimeout(10000); connection.setReadTimeout(20000);
                    if (cookie != null) connection.setRequestProperty("Cookie", cookie);
                    if (agent != null) connection.setRequestProperty("User-Agent", agent);
                    try {
                        int status = connection.getResponseCode();
                        if (status >= 300 && status < 400) {
                            String location = connection.getHeaderField("Location"); if (location == null) throw new IOException("Download non disponibile");
                            target = new URL(new URL(target), location).toString(); continue;
                        }
                        if (status != 200) throw new IOException("HTTP " + status);
                        try (InputStream input = connection.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                            MainActivity.copy(input, out); bytes = out.toByteArray(); break;
                        }
                    } finally { connection.disconnect(); }
                }
                if (bytes == null) throw new IOException("Troppi reindirizzamenti");
                File dir = new File(getCacheDir(), "exports"); if (!dir.exists() && !dir.mkdirs()) throw new IOException("Archivio non disponibile");
                boolean pdf = A4PdfAdapter.isPdf(bytes);
                File file = new File(dir, "GLS-" + System.currentTimeMillis() + (pdf ? ".pdf" : ".bin"));
                try (OutputStream out = new FileOutputStream(file)) { out.write(bytes); }
                runOnUiThread(() -> {
                    if (destroyed) return;
                    if (pdf) { presentPdf(file); return; }
                    AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("Documento GLS scaricato")
                            .setNegativeButton("Chiudi", null).setNeutralButton("Condividi", (d, w) -> share(file, pdf ? "application/pdf" : type));
                    dialog.show();
                });
            } catch (Exception e) { runOnUiThread(() -> { if (!destroyed) Toast.makeText(this, "Download non riuscito: " + e.getMessage(), Toast.LENGTH_LONG).show(); }); }
        });
    }
    private void captureDownload(WebView web, String url) {
        if (!OriginPolicy.isGls(web.getUrl())) return;
        web.evaluateJavascript("window.__labelBridgeDownload && window.__labelBridgeDownload(" + gson.toJson(url) + ")", null);
    }
    static byte[] decodePdf(String data) {
        if (data.startsWith("data:application/pdf")) {
            int comma = data.indexOf(',');
            if (comma < 0 || !data.substring(0, comma).endsWith(";base64")) throw new IllegalArgumentException("Formato PDF non supportato");
            data = data.substring(comma + 1);
        }
        if (data.length() > (BridgeApi.MAX_BODY * 4L / 3 + 4096)) throw new IllegalArgumentException("Il documento supera 10 MB");
        byte[] bytes = Base64.getMimeDecoder().decode(data);
        if (bytes.length > BridgeApi.MAX_BODY || !A4PdfAdapter.isPdf(bytes)) throw new IllegalArgumentException("Documento PDF non valido");
        return bytes;
    }
    private void savePdf(byte[] bytes) {
        savePdf(bytes, false);
    }
    private void savePdf(byte[] bytes, boolean printImmediately) {
        // Leave the synchronous JavaScript bridge quickly; disk IO and dialogs follow asynchronously.
        runtime.background.execute(() -> {
            try {
                File dir = new File(getCacheDir(), "exports");
                if (!dir.exists() && !dir.mkdirs()) throw new IOException("Archivio non disponibile");
                File file = File.createTempFile("GLS-A4-", ".pdf", dir);
                try (OutputStream out = new FileOutputStream(file)) { out.write(bytes); }
                runOnUiThread(() -> {
                    if (destroyed) return;
                    if (printImmediately) { if (!documents.contains(file)) documents.add(0, file); printPdf(file); }
                    else presentPdf(file);
                });
            } catch (IOException e) { runOnUiThread(() -> {
                if (!destroyed) Toast.makeText(this, "PDF non salvato: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }); }
        });
    }
    private void presentPdf(File file) {
        if (!documents.contains(file)) documents.add(0, file);
        if (documentDialog != null && documentDialog.isShowing()) return;
        documentDialog = new AlertDialog.Builder(this).setTitle("Documento GLS · stampa A4")
                .setMessage("Scegli la stampante desiderata tra quelle disponibili nel pannello Android e verifica il formato A4.")
                .setPositiveButton("Scegli stampante…", (d, w) -> printPdf(file))
                .setNeutralButton("Condividi", (d, w) -> share(file, "application/pdf"))
                .setNegativeButton("Dopo", null).show();
    }
    private PrintAttributes a4() {
        return new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build();
    }
    private void printPdf(File file) {
        try {
            PrintManager manager = (PrintManager) getSystemService(PRINT_SERVICE);
            if (manager == null) throw new IllegalStateException("Servizio di stampa Android non disponibile");
            manager.print("GLS · distinta A4", new A4PdfAdapter(file), a4());
        } catch (Exception e) { Toast.makeText(this, "Stampa non avviata: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }
    private void confirmPagePrint(WebView web) {
        new AlertDialog.Builder(this).setTitle("Stampa pagina visualizzata")
                .setMessage("Questa funzione stampa la pagina web attuale. Per una distinta PDF usa il comando del sito che genera la distinta e seleziona la stampante nel pannello Android.")
                .setNegativeButton("Annulla", null).setPositiveButton("Stampa pagina…", (d, w) -> {
                    try {
                        PrintManager manager = (PrintManager) getSystemService(PRINT_SERVICE);
                        if (manager == null) throw new IllegalStateException("Servizio di stampa non disponibile");
                        manager.print("GLS · pagina A4", web.createPrintDocumentAdapter("GLS · pagina A4"), a4());
                    } catch (Exception e) { Toast.makeText(this, "Stampa non avviata: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
                }).show();
    }
    private void showMenu() {
        PopupMenu menu = new PopupMenu(this, overflow);
        menu.getMenu().add("Documenti A4 ricevuti").setOnMenuItemClickListener(item -> {
            if (documents.isEmpty()) {
                new AlertDialog.Builder(this).setTitle("Distinte di spedizione")
                        .setMessage("Genera la distinta PDF dal sito GLS: potrai scegliere la stampante dal pannello Android senza aprire Chrome.")
                        .setPositiveButton("OK", null).show();
            } else {
                String[] names = new String[documents.size()]; for (int i = 0; i < names.length; i++) names[i] = documents.get(i).getName();
                new AlertDialog.Builder(this).setTitle("Documenti A4 ricevuti")
                        .setItems(names, (d, which) -> presentPdf(documents.get(which))).setNegativeButton("Chiudi", null).show();
            }
            return true;
        });
        menu.getMenu().add("Stampa pagina visualizzata…").setOnMenuItemClickListener(item -> { confirmPagePrint(current()); return true; });
        menu.getMenu().add("Impostazioni stampante").setOnMenuItemClickListener(item -> {
            startActivity(new Intent(this, MainActivity.class).putExtra("showSettings", true)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)); finish(); return true;
        });
        menu.getMenu().add("Esci dall'app").setOnMenuItemClickListener(item -> { finishAffinity(); return true; });
        menu.show();
    }
    private void share(File file, String type) {
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", file);
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType(type == null ? "application/octet-stream" : type)
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Apri documento GLS"));
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 40 && fileCallback != null) { fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data)); fileCallback = null; }
    }
    private void closePopup(WebView view) {
        if (views.size() > 1 && views.contains(view)) { pagePrintRequests.remove(view); views.remove(view); content.removeView(view); view.destroy(); }
    }
    private void goBack() {
        if (views.isEmpty()) { finish(); return; }
        if (current().canGoBack()) current().goBack(); else if (views.size() > 1) closePopup(current()); else finish();
    }
    @Override protected void onDestroy() {
        destroyed = true;
        if (documentDialog != null) documentDialog.dismiss();
        if (fileCallback != null) { fileCallback.onReceiveValue(null); fileCallback = null; }
        for (WebView view : views) { view.stopLoading(); content.removeView(view); view.destroy(); } views.clear(); super.onDestroy();
    }
    private Button toolbar(LinearLayout parent, String label, Runnable action) {
        Button button = new Button(this); button.setText(label); button.setTextSize(22); button.setAllCaps(false);
        int size = Math.round(48 * getResources().getDisplayMetrics().density);
        button.setMinWidth(0); button.setMinimumWidth(0); button.setPadding(0, 0, 0, 0);
        button.setContentDescription(label.equals("‹") ? "Indietro" : label.equals("↻") ? "Ricarica pagina" : "Menu");
        button.setOnClickListener(v -> action.run()); parent.addView(button, new LinearLayout.LayoutParams(size, size)); return button;
    }
}
