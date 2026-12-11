package it.labelbridge.android;

import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.io.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
@LooperMode(LooperMode.Mode.PAUSED)
public class AppTest {
    @Test public void configurationScreenOpensWithoutIntuneOrPrinter() {
        org.robolectric.android.controller.ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity activity = controller.get();
        assertNotNull(activity.findViewById(android.R.id.content)); assertFalse(activity.isFinishing());
        assertFalse(hasText(activity.findViewById(android.R.id.content), "Diagnosi stampa"));
        assertFalse(hasText(activity.findViewById(android.R.id.content), "Acquisisci il prossimo lavoro di stampa"));
        assertFalse(hasText(activity.findViewById(android.R.id.content), "Esporta acquisizione ZPL"));
        controller.pause().stop().destroy();
    }
    private boolean hasText(android.view.View view, String text) {
        if (view instanceof android.widget.TextView && text.contentEquals(((android.widget.TextView) view).getText())) return true;
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) if (hasText(group.getChildAt(i), text)) return true;
        }
        return false;
    }
    @Test public void retiringDiagnosticsRemovesOnlyPrivateCaptureFiles() throws Exception {
        android.content.Context app = RuntimeEnvironment.getApplication();
        File directory = new File(app.getFilesDir(), "print-diagnostics"); directory.mkdirs();
        File capture = new File(directory, "capture.zip"), pending = new File(directory, "capture-old.tmp");
        File unrelated = new File(directory, "unrelated.txt"), document = new File(app.getFilesDir(), "distinta.pdf");
        for (File file : new File[]{capture, pending, unrelated, document}) java.nio.file.Files.write(file.toPath(), new byte[]{42});
        AppRuntime.discardLegacyDiagnostics(app);
        assertFalse(capture.exists()); assertFalse(pending.exists());
        assertArrayEquals(new byte[]{42}, java.nio.file.Files.readAllBytes(unrelated.toPath()));
        assertArrayEquals(new byte[]{42}, java.nio.file.Files.readAllBytes(document.toPath()));
    }
    @Test public void tlsIdentityIsPerInstallationAndHasLocalhostNames() throws Exception {
        BridgeApplication application = (BridgeApplication) RuntimeEnvironment.getApplication();
        SettingsStore settings = new SettingsStore(application); TlsIdentity tls = new TlsIdentity(application, settings);
        assertNotNull(tls.create()); assertTrue(tls.certificate().isFile());
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(new File(application.getFilesDir(), "local-tls.p12"))) { store.load(in, settings.tlsPassword().toCharArray()); }
        X509Certificate cert = (X509Certificate) store.getCertificate("localhost");
        assertTrue(cert.getSubjectAlternativeNames().stream().anyMatch(item -> item.contains("localhost")));
        assertTrue(cert.getSubjectAlternativeNames().stream().anyMatch(item -> item.contains("127.0.0.1")));
    }
    @Test public void pdfForAndroidPreservesEveryOriginalByte() throws Exception {
        byte[] pdf = "%PDF-1.4\nDistinta GLS\n%%EOF".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(A4PdfAdapter.isPdf(pdf));
        assertArrayEquals(pdf, BrowserActivity.decodePdf("data:application/pdf;base64," + java.util.Base64.getEncoder().encodeToString(pdf)));
        File source = File.createTempFile("distinta", ".pdf", RuntimeEnvironment.getApplication().getCacheDir());
        java.nio.file.Files.write(source.toPath(), pdf);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new A4PdfAdapter(source).copyTo(output, new android.os.CancellationSignal());
        assertArrayEquals(pdf, output.toByteArray());
    }
    @Test public void cancelledAndroidPrintWritesNoBytes() throws Exception {
        android.os.CancellationSignal cancel = new android.os.CancellationSignal(); cancel.cancel();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try { new A4PdfAdapter(new File("unused.pdf")).copyTo(output, cancel); fail("Cancellation ignored"); }
        catch (android.os.OperationCanceledException expected) { assertEquals(0, output.size()); }
    }
    @Test public void pdfRouteRejectsOtherDocumentsAndOversizedData() {
        for (String invalid : new String[]{"Xm5vdC1hLXBkZg==", "data:application/pdf,not-base64", "A".repeat(14 * 1024 * 1024)}) {
            try { BrowserActivity.decodePdf(invalid); fail("Invalid PDF accepted"); }
            catch (IllegalArgumentException expected) { }
        }
        assertFalse(A4PdfAdapter.isPdf("^XA^XZ".getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
    }
    @Test public void existingInstallGets100By150AndCustomFormatSurvivesReload() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        android.content.SharedPreferences previous = app.getSharedPreferences("printer", android.content.Context.MODE_PRIVATE);
        previous.edit().clear().putString("host", "192.0.2.5").putString("alias", "Zebra reparto").commit();
        SettingsStore settings = new SettingsStore(app);
        assertEquals(100, settings.get().label.widthMm, 0); assertEquals(150, settings.get().label.heightMm, 0);
        assertEquals(203, settings.get().label.dpi); assertTrue(settings.get().label.enabled);
        assertTrue(settings.get().label.autoFit); assertEquals(2, settings.get().label.marginMm, 0);
        assertEquals("192.0.2.5", settings.get().host);
        settings.save(new local.wlcs.BridgeConfig("192.0.2.5", "Zebra reparto", 9100, 1412, 1443,
                new local.wlcs.LabelFormat(80.5, 120, 300, false)));
        local.wlcs.LabelFormat restored = new SettingsStore(app).get().label;
        assertEquals(80.5, restored.widthMm, 0); assertEquals(120, restored.heightMm, 0);
        assertEquals(300, restored.dpi); assertFalse(restored.enabled);
    }
    @Test public void actualQueueSendsConfiguredAreaAndCanPreserveOriginalZpl() throws Exception {
        java.util.concurrent.ExecutorService receiver = java.util.concurrent.Executors.newSingleThreadExecutor();
        PrinterQueue queue = new PrinterQueue(RuntimeEnvironment.getApplication(), event -> {}); queue.enable(true);
        String original = "^XA^PW812^LL1218^FO20,30^FD1234567890^FS^XZ";
        try (java.net.ServerSocket server = new java.net.ServerSocket(0, 2, java.net.InetAddress.getByName("127.0.0.1"))) {
            server.setSoTimeout(5000);
            for (boolean enabled : new boolean[]{true, false}) {
                java.util.concurrent.Future<byte[]> received = receiver.submit(() -> {
                    try (java.net.Socket socket = server.accept(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                        socket.setSoTimeout(5000); byte[] buffer = new byte[1024]; int n;
                        while ((n = socket.getInputStream().read(buffer)) != -1) out.write(buffer, 0, n);
                        return out.toByteArray();
                    }
                });
                local.wlcs.BridgeConfig config = new local.wlcs.BridgeConfig("127.0.0.1", "Zebra test", server.getLocalPort(), 1412, 1443,
                        new local.wlcs.LabelFormat(100, 150, 203, enabled));
                queue.commands(java.util.Collections.singletonList(original), 0, true, config);
                String expected = enabled ? "^XA^PW800^LL1200^FO20,30^FD1234567890^FS^XZ" : original;
                assertArrayEquals(local.wlcs.TcpTransport.lowBytes(expected), received.get(5, java.util.concurrent.TimeUnit.SECONDS));
            }
            try {
                queue.commands(java.util.Arrays.asList(original, "^XA^CC!^XZ"), 0, true,
                        new local.wlcs.BridgeConfig("127.0.0.1", "Zebra test", server.getLocalPort(), 1412, 1443));
                fail("Partially unsupported job accepted");
            } catch (IllegalArgumentException expected) { }
        } finally {
            queue.cancelAll();
            java.util.concurrent.ThreadPoolExecutor worker = org.robolectric.util.ReflectionHelpers.getField(queue, "worker");
            worker.shutdownNow(); receiver.shutdownNow();
        }
    }
}
