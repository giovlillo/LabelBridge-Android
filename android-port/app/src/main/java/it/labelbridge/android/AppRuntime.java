package it.labelbridge.android;

import android.content.Context;
import android.os.Build;
import local.wlcs.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;

final class AppRuntime {
    final SettingsStore settings;
    final TlsIdentity tls;
    final PrinterQueue queue;
    final BridgeApi api;
    final NetworkPrinters networkPrinters;
    final ExecutorService background = Executors.newSingleThreadExecutor();
    private final List<LocalHttpServer> servers = new ArrayList<>();
    private final ArrayDeque<String> events = new ArrayDeque<>();
    volatile boolean enabled;
    volatile String serverStatus = "Servizio arrestato";
    AppRuntime(Context context) {
        settings = new SettingsStore(context); tls = new TlsIdentity(context, settings);
        discardLegacyDiagnostics(context);
        queue = new PrinterQueue(context, this::event);
        networkPrinters = new NetworkPrinters(context, settings::alias);
        BridgeApi.Files files;
        try { files = new PrivateFiles(new File(context.getFilesDir(), "documents")); }
        catch (IOException e) { files = (path, p) -> { throw new IOException("Archivio non disponibile"); }; }
        api = new BridgeApi(settings::get, queue, files, Build.MANUFACTURER + " " + Build.MODEL, networkPrinters::names);
    }
    static void discardLegacyDiagnostics(Context context) {
        // Remove only the private files created by the retired capture feature.
        // Manually exported ZIPs and all other application data are untouched.
        File directory = new File(context.getFilesDir(), "print-diagnostics");
        File[] files = directory.listFiles();
        if (files != null) for (File file : files) {
            String name = file.getName();
            if (file.isFile() && (name.equals("capture.zip") || name.startsWith("capture-") && name.endsWith(".tmp"))) file.delete();
        }
        directory.delete();
    }
    synchronized void event(String value) {
        String time = new SimpleDateFormat("HH:mm:ss", Locale.ITALY).format(new Date());
        events.addFirst(time + "  " + value); while (events.size() > 80) events.removeLast();
    }
    synchronized String history() { return events.isEmpty() ? "Nessun lavoro ricevuto." : String.join("\n\n", events); }
    void start() {
        networkPrinters.refresh(false);
        stopServers();
        BridgeConfig config;
        try { config = settings.get(); }
        catch (Exception e) { enabled = false; queue.enable(false); serverStatus = "Configura prima la Zebra"; event(serverStatus); return; }
        enabled = true; queue.enable(true);
        List<String> errors = new ArrayList<>();
        try {
            ServerSocket http = new ServerSocket(); http.setReuseAddress(true);
            try { http.bind(new InetSocketAddress("127.0.0.1", config.httpPort)); }
            catch (IOException e) { http.close(); throw e; }
            LocalHttpServer server = new LocalHttpServer(http, api); server.start(); servers.add(server);
        } catch (Exception e) { errors.add("HTTP " + config.httpPort + ": " + e.getClass().getSimpleName()); }
        try {
            SSLContext ssl = tls.create();
            SSLServerSocket https = (SSLServerSocket) ssl.getServerSocketFactory().createServerSocket(); https.setReuseAddress(true);
            List<String> protocols = new ArrayList<>();
            for (String value : https.getSupportedProtocols()) if (value.equals("TLSv1.2") || value.equals("TLSv1.3")) protocols.add(value);
            https.setEnabledProtocols(protocols.toArray(new String[0]));
            try { https.bind(new InetSocketAddress("127.0.0.1", config.httpsPort)); }
            catch (IOException e) { https.close(); throw e; }
            LocalHttpServer server = new LocalHttpServer(https, api); server.start(); servers.add(server);
        } catch (Exception e) { errors.add("HTTPS " + config.httpsPort + ": " + e.getClass().getSimpleName()); }
        serverStatus = errors.isEmpty() ? "Pronto · HTTP " + config.httpPort + " / HTTPS " + config.httpsPort
                : "Portale integrato pronto · " + String.join(" · ", errors);
        event(serverStatus);
    }
    void stop() { enabled = false; queue.enable(false); queue.cancelAll(); stopServers(); serverStatus = "Servizio arrestato"; event(serverStatus); }
    private void stopServers() {
        for (LocalHttpServer server : servers) try { server.close(); } catch (IOException ignored) { }
        servers.clear();
    }
    void testLabel() {
        BridgeConfig config = settings.get(); LabelFormat label = config.label;
        int dots = label.dpi == 203 ? 8 : 12, inset = 2 * dots;
        String test = "^XA" + label.commands()
                + "^FO" + inset + "," + inset + "^GB" + Math.max(1, label.widthDots() - 2 * inset) + ","
                + Math.max(1, label.heightDots() - 2 * inset) + "," + Math.max(1, dots / 4) + "^FS"
                + "^FO" + 4 * dots + "," + 5 * dots + "^A0N," + 3 * dots + "," + 3 * dots + "^FDLabelBridge - TEST^FS"
                + "^FO" + 4 * dots + "," + 10 * dots + "^A0N," + 3 * dots + "," + 3 * dots
                + "^FD" + label.widthMm + " x " + label.heightMm + " mm - " + label.dpi + " dpi^FS"
                + "^FO" + 4 * dots + "," + 18 * dots + "^BY" + Math.max(1, dots / 4)
                + "^BCN," + 8 * dots + ",Y,N,N^FD1234567890^FS^XZ";
        // This test measures the physical paper: keep its configured 2 mm border,
        // rather than fitting a second time as if it were an incoming GLS layout.
        BridgeConfig testConfig = new BridgeConfig(config.host, config.alias, config.port, config.httpPort, config.httpsPort,
                new LabelFormat(label.widthMm, label.heightMm, label.dpi, label.enabled, false, label.marginMm));
        queue.commands(Collections.singletonList(test), 0, true, testConfig);
    }
    void queueZpl(String value) { queue.commands(Collections.singletonList(value), 0, true, settings.get()); }
}
