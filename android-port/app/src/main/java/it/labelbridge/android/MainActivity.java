package it.labelbridge.android;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import local.wlcs.BridgeConfig;
import local.wlcs.LabelFormat;
import java.io.*;
import java.net.*;

public final class MainActivity extends Activity {
    private AppRuntime runtime;
    private EditText host, alias, port, http, https;
    private EditText labelWidth, labelHeight, labelMargin;
    private Spinner labelDpi;
    private CheckBox applyLabelFormat, autoFitLabel;
    private TextView status, history;
    private TextView networkPrinterStatus;
    private LinearLayout settingsPanel;
    private Button settingsToggle;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() { @Override public void run() {
        if (status != null) { status.setText(runtime.serverStatus + "\nLavori in coda: " + runtime.queue.pending()); history.setText(runtime.history()); }
        if (networkPrinterStatus != null) networkPrinterStatus.setText(runtime.networkPrinters.state());
        handler.postDelayed(this, 1000);
    }};
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); runtime = ((BridgeApplication) getApplication()).runtime();
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(Color.rgb(242, 246, 248));
        LinearLayout layout = new LinearLayout(this); layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(dp(24), dp(20), dp(24), dp(28)); scroll.addView(layout);
        TextView title = text("LabelBridge", 30); title.setTypeface(null, Typeface.BOLD); layout.addView(title);
        layout.addView(text("Etichette GLS · Zebra in rete", 16));
        LinearLayout access = card(layout, "Apri GLS");
        button(access, "Apri GLS nell’app", () -> openGls(false), true);
        button(access, "Apri GLS nel browser esterno", () -> openGls(true), false);
        status = text("Configura la stampante per iniziare", 16); status.setPadding(0, dp(18), 0, dp(18)); layout.addView(status);
        settingsToggle = new Button(this); settingsToggle.setAllCaps(false);
        layout.addView(settingsToggle, new LinearLayout.LayoutParams(-1, -2));
        settingsPanel = new LinearLayout(this); settingsPanel.setOrientation(LinearLayout.VERTICAL); layout.addView(settingsPanel);
        settingsToggle.setOnClickListener(v -> showSettings(settingsPanel.getVisibility() != View.VISIBLE));
        showSettings(getIntent().getBooleanExtra("showSettings", false) || runtime.settings.host().trim().isEmpty());
        LinearLayout config = card(settingsPanel, "La tua stampante");
        host = field(config, "Indirizzo IP o nome della Zebra", runtime.settings.host(), false);
        alias = field(config, "Nome stampante nel portale GLS", runtime.settings.alias(), false);
        port = field(config, "Porta stampante", "" + runtime.settings.number("port", 9100), true);
        LinearLayout label = card(settingsPanel, "Formato etichette Zebra");
        labelWidth = field(label, "Larghezza etichetta (mm)", runtime.settings.labelWidth(), false);
        labelHeight = field(label, "Altezza etichetta (mm)", runtime.settings.labelHeight(), false);
        labelWidth.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        labelHeight.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        label.addView(text("Risoluzione della Zebra", 14)); labelDpi = new Spinner(this);
        ArrayAdapter<String> dpiOptions = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
                new String[]{"203 dpi · 8 punti/mm", "300 dpi · 12 punti/mm"});
        dpiOptions.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        labelDpi.setAdapter(dpiOptions); labelDpi.setSelection(runtime.settings.number("labelDpi", 203) == 300 ? 1 : 0); label.addView(labelDpi);
        applyLabelFormat = new CheckBox(this); applyLabelFormat.setText("Applica dimensioni allo ZPL");
        applyLabelFormat.setChecked(runtime.settings.applyLabelFormat()); label.addView(applyLabelFormat);
        autoFitLabel = new CheckBox(this); autoFitLabel.setText("Adatta il contenuto all'etichetta");
        autoFitLabel.setChecked(runtime.settings.autoFitLabel()); label.addView(autoFitLabel);
        labelMargin = field(label, "Margine di sicurezza (mm)", runtime.settings.labelMargin(), false);
        labelMargin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        label.addView(text("Valori iniziali: 100 × 150 mm, 203 dpi e margine 2 mm. L'adattamento riduce il layout solo dove necessario e mantiene nativi i codici a barre. Prova una spedizione e verifica i codici con il lettore. Disattiva Adatta il contenuto per il comportamento precedente; disattiva Applica dimensioni per inviare lo ZPL originale. Le distinte restano A4.", 14));
        button(settingsPanel, "Salva e avvia", () -> { if (save()) startPrinting(); }, true);
        LinearLayout a4 = card(settingsPanel, "Stampanti per le distinte A4");
        a4.addView(text("Il portale mostra i nomi delle stampanti di rete rilevate. Puoi anche usare Scegli stampante A4 per aprire l'elenco Android e scegliere qualsiasi stampante disponibile. Conferma il dispositivo e il formato A4 nel pannello di stampa.", 14));
        networkPrinterStatus = text(runtime.networkPrinters.state(),14); a4.addView(networkPrinterStatus);
        button(a4,"Aggiorna stampanti di rete",() -> runtime.networkPrinters.refresh(true),false);
        button(a4, "Impostazioni stampa Android", () -> {
            try { startActivity(new Intent(Settings.ACTION_PRINT_SETTINGS)); }
            catch (ActivityNotFoundException e) { toast("Apri Impostazioni Android e cerca Stampa per configurare le stampanti"); }
        }, false);
        LinearLayout tools = card(settingsPanel, "Prova la connessione");
        button(tools, "Verifica collegamento LAN", this::testConnection, false);
        button(tools, "Stampa un’etichetta di prova", () -> {
            if (!save()) return;
            if (!runtime.enabled) { toast("Avvia prima il servizio con Salva e avvia"); return; }
            try { runtime.testLabel(); toast("Etichetta di prova in coda"); } catch (Exception e) { toast(e.getMessage()); }
        }, false);
        button(tools, "Importa un file ZPL/EPL", this::importFile, false);
        tools.addView(text("La prova usa le dimensioni salvate. Cambiando formato, verifica sempre l'etichetta e la lettura dei codici a barre.", 14));
        LinearLayout advanced = card(settingsPanel, "Browser esterno · facoltativo");
        advanced.addView(text("Il portale integrato funziona senza installare certificati. Queste porte servono alla compatibilità WLCS con altri browser.", 14));
        http = field(advanced, "Porta HTTP locale", "" + runtime.settings.number("httpPort", 1412), true);
        https = field(advanced, "Porta HTTPS locale", "" + runtime.settings.number("httpsPort", 1443), true);
        button(advanced, "Esporta certificato locale", this::exportCertificate, false);
        LinearLayout jobs = card(layout, "Attività di stampa"); history = text("", 14); history.setTextIsSelectable(true); jobs.addView(history);
        button(jobs, "Interrompi la coda", () -> { runtime.queue.cancelAll(); toast("Interruzione richiesta. Verifica le etichette già ricevute dalla Zebra."); }, false);
        button(layout, "Arresta servizio", () -> startService(new Intent(this, BridgeService.class).setAction(BridgeService.STOP)), false);
        layout.addView(text("LabelBridge " + BuildConfig.VERSION_NAME + " · compatibilità WLCS 1.5.0", 12));
        layout.addView(text("Autore: Giovanni Lillo", 12));
        layout.setFocusableInTouchMode(true); layout.requestFocus();
        SystemBars.setContent(this, scroll);
    }
    private void showSettings(boolean visible) {
        settingsPanel.setVisibility(visible ? View.VISIBLE : View.GONE);
        settingsToggle.setText(visible ? "Nascondi impostazioni" : "Mostra impostazioni");
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent);
        if (intent.getBooleanExtra("showSettings", false)) showSettings(true);
    }
    private void openGls(boolean external) {
        // Operators open the saved configuration. Editing an IP must require Save.
        try { runtime.settings.get(); }
        catch (Exception e) { showSettings(true); toast("Configura la Zebra e premi Salva e avvia prima di aprire GLS"); return; }
        if (!startPrinting()) return;
        try { startActivity(external ? new Intent(Intent.ACTION_VIEW, Uri.parse("https://weblabeling.gls-italy.com/"))
                : new Intent(this, BrowserActivity.class)); }
        catch (ActivityNotFoundException e) { toast("Browser esterno non disponibile sul tablet"); }
    }
    private boolean save() {
        try {
            LabelFormat label = new LabelFormat(decimal(labelWidth), decimal(labelHeight), labelDpi.getSelectedItemPosition() == 1 ? 300 : 203,
                    applyLabelFormat.isChecked(), autoFitLabel.isChecked(), decimal(labelMargin));
            runtime.settings.save(new BridgeConfig(host.getText().toString(), alias.getText().toString(), number(port), number(http), number(https), label)); return true;
        } catch (Exception e) { toast(e instanceof NumberFormatException ? "Controlla i campi numerici" : e.getMessage()); return false; }
    }
    private boolean startPrinting() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        try { startForegroundService(new Intent(this, BridgeService.class)); return true; }
        catch (Exception e) { toast("Avvio non riuscito: " + e.getMessage()); return false; }
    }
    private void testConnection() {
        if (!save()) return; BridgeConfig config = runtime.settings.get(); toast("Verifica in corso…");
        runtime.background.execute(() -> {
            String result;
            try (Socket socket = new Socket()) { socket.connect(new InetSocketAddress(config.host, config.port), 5000); result = "Zebra raggiungibile su " + config.host + ":" + config.port; }
            catch (Exception e) { result = "Collegamento non riuscito. Controlla IP, porta e rete del tablet."; }
            runtime.event(result); final String message = result; runOnUiThread(() -> toast(message));
        });
    }
    private void importFile() {
        if (!save()) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, 20);
    }
    private void exportCertificate() {
        if (!runtime.tls.certificate().isFile()) { toast("Avvia il servizio e attendi la creazione del certificato"); return; }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/x-x509-ca-cert").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_TITLE, "LabelBridge-CA.cer"); startActivityForResult(intent, 21);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        runtime.background.execute(() -> {
            try {
                if (request == 21) {
                    try (InputStream input = new FileInputStream(runtime.tls.certificate()); OutputStream out = getContentResolver().openOutputStream(uri)) { copy(input, out); }
                    runOnUiThread(() -> toast("Certificato esportato"));
                } else if (request == 20) {
                    byte[] bytes;
                    try (InputStream input = getContentResolver().openInputStream(uri); ByteArrayOutputStream out = new ByteArrayOutputStream()) { copy(input, out); bytes = out.toByteArray(); }
                    if (bytes.length > 4 && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F') {
                        runOnUiThread(() -> toast("Seleziona un file ZPL o EPL per la Zebra")); return;
                    }
                    runOnUiThread(() -> new AlertDialog.Builder(this).setTitle("Invia alla Zebra")
                            .setMessage("Inviare questo file ZPL/EPL alla Zebra?")
                            .setNegativeButton("Annulla", null).setPositiveButton("Stampa", (dialog, which) -> {
                                try {
                                    StringBuilder raw = new StringBuilder(bytes.length); for (byte b : bytes) raw.append((char) (b & 255)); runtime.queueZpl(raw.toString());
                                    toast("File in coda");
                                } catch (Exception e) { toast(e.getMessage()); }
                            }).show());
                }
            } catch (Exception e) { runOnUiThread(() -> toast("Operazione non riuscita: " + e.getMessage())); }
        });
    }
    static void copy(InputStream input, OutputStream output) throws IOException {
        if (input == null || output == null) throw new IOException("File non disponibile");
        byte[] buffer = new byte[8192]; int count, total = 0;
        while ((count = input.read(buffer)) != -1) { total += count; if (total > 10 * 1024 * 1024) throw new IOException("Il file supera 10 MB"); output.write(buffer, 0, count); }
    }
    @Override protected void onResume() { super.onResume(); runtime.networkPrinters.refresh(false); handler.post(refresh); }
    @Override protected void onPause() { handler.removeCallbacks(refresh); super.onPause(); }
    private int number(EditText field) { return Integer.parseInt(field.getText().toString().trim()); }
    private double decimal(EditText field) { return Double.parseDouble(field.getText().toString().trim().replace(',', '.')); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView text(String value, int size) { TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(Color.rgb(27, 44, 54)); return t; }
    private LinearLayout card(LinearLayout parent, String heading) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(18), dp(18), dp(18), dp(18)); card.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.setMargins(0, dp(16), 0, dp(8)); parent.addView(card, params);
        TextView title = text(heading, 20); title.setTypeface(null, Typeface.BOLD); card.addView(title); return card;
    }
    private EditText field(LinearLayout parent, String label, String value, boolean numeric) {
        TextView caption = text(label, 14); caption.setPadding(0, dp(12), 0, 0); parent.addView(caption);
        EditText input = new EditText(this); input.setText(value); input.setSingleLine(true); input.setTextSize(17);
        input.setInputType(numeric ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); parent.addView(input); return input;
    }
    private void button(LinearLayout parent, String label, Runnable action, boolean primary) {
        Button button = new Button(this); button.setText(label); button.setAllCaps(false); button.setMinHeight(dp(50));
        if (primary) { button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(21, 94, 117))); button.setTextColor(Color.WHITE); }
        button.setOnClickListener(v -> action.run()); parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
    }
    private void toast(String message) { Toast.makeText(this, message == null ? "Operazione non riuscita" : message, Toast.LENGTH_LONG).show(); }
}
