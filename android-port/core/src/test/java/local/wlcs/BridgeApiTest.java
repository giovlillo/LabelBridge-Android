package local.wlcs;

import com.google.gson.*;
import org.junit.Test;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import static org.junit.Assert.*;

public class BridgeApiTest {
    private final BridgeConfig config = new BridgeConfig("192.0.2.5", "Zebra ZD421", 9100, 1412, 1443);
    private final List<String> sent = new ArrayList<>();
    private final BridgeApi api = new BridgeApi(() -> config, new BridgeApi.Printing() {
        public String commands(List<String> commands, int pause, boolean raw, BridgeConfig c) { sent.addAll(commands); return "test"; }
    }, null, "Lenovo Test");
    @Test public void metadataPreservesCompatibilityFieldsAndNulls() {
        assertEquals("WLCS", JsonParser.parseString(api.handle("GET", "/", "").body).getAsString());
        ApiResponse r = api.handle("GET", "/GetInfo", ""); assertEquals(200, r.status);
        JsonObject p = JsonParser.parseString(r.body).getAsJsonObject();
        assertEquals("1.5.0", p.get("Version").getAsString()); assertTrue(p.get("Exception").isJsonNull());
        assertEquals(7, p.size());
        assertTrue(JsonParser.parseString(api.handle("POST", "/IsRunning", "").body).getAsJsonObject().get("IsRunning").getAsBoolean());
        assertEquals(405, api.handle("GET", "/IsRunning", "").status);
    }
    @Test public void networkAndDriverPathsQueueOriginalCommands() {
        ApiResponse r = api.handle("POST", "/PrintGlsViaNetwork", "{\"PrinterName\":\"192.0.2.5\",\"Port\":9100,\"Command\":\"^XA^XZ\"}");
        assertEquals(200, r.status); assertEquals("\"\"", r.body); assertEquals("", JsonParser.parseString(r.body).getAsString()); assertEquals("^XA^XZ", sent.get(0));
        r = api.handle("POST", "/PrintZplViaDriver", "{\"PrinterName\":\"Zebra ZD421\",\"ZplCommandList\":[\"one\",\"two\"],\"PauseBetweenPrints\":3}");
        assertEquals(200, r.status); assertEquals(Arrays.asList("^XA^XZ", "one", "two"), sent);
        assertEquals(400, api.handle("POST", "/PrintZplViaDriver", "{\"ZplCommandList\":[]}").status);
        assertEquals(400, api.handle("POST", "/PrintGlsViaNetwork", "broken-json").status);
        assertEquals(501, api.handle("POST", "/PrintPdf", "{}").status);
        assertEquals(3, sent.size());
    }
    @Test public void portalListsBothZebraAndSeparateAndroidA4Destination() {
        ApiResponse response = api.handle("POST", "/GetPrintersList", "{}");
        assertEquals(200, response.status);
        JsonArray names = JsonParser.parseString(response.body).getAsJsonObject().getAsJsonArray("PrinterNames");
        assertEquals(2, names.size()); assertEquals(config.alias, names.get(0).getAsString());
        assertEquals(BridgeConfig.A4_PRINTER, names.get(1).getAsString()); assertTrue(sent.isEmpty());
    }
    @Test public void a4DestinationCanNeverBeSentThroughThermalPrinterRoutes() {
        for (String route : new String[]{"/PrintGlsViaNetwork", "/PrintZplViaDriver", "/PrintEpl", "/PrintGlsViaSerialPort", "/PrintZplViaSerialPort"}) {
            JsonObject body = new JsonObject(); body.addProperty("PrinterName", BridgeConfig.A4_PRINTER);
            body.addProperty("Command", "^XA^XZ");
            JsonArray commands = new JsonArray(); commands.add("^XA^XZ"); body.add("ZplCommandList", commands); body.add("EplCommandList", commands);
            assertEquals(400, api.handle("POST", route, body.toString()).status);
        }
        assertTrue(sent.isEmpty());
    }
    @Test public void actualDiscoveredNamesArePublishedDynamicallyWithoutManufacturerAliases() {
        List<String> discovered = new ArrayList<>(Arrays.asList("Office Laser 2", "office laser 2", "Studio A4", config.alias));
        BridgeApi dynamic = new BridgeApi(() -> config, null, null, "test", () -> discovered);
        JsonArray names = JsonParser.parseString(dynamic.handle("POST","/GetPrintersList","{}").body).getAsJsonObject().getAsJsonArray("PrinterNames");
        assertEquals("[\"Zebra ZD421\",\"Office Laser 2\",\"Studio A4\",\"" + BridgeConfig.A4_PRINTER + "\"]",names.toString());
        discovered.clear(); discovered.add("New Office Printer");
        String updated = dynamic.handle("POST","/GetPrintersList","{}").body;
        assertTrue(updated.contains("New Office Printer")); assertFalse(updated.contains("Office Laser 2")); assertFalse(updated.contains("UTAX"));
    }
    @Test public void discoveredAndObsoleteDestinationsCannotFallBackToZebra() {
        for (String name : new String[]{"Office Laser 2", "Old printer", "UTAX A4 (stampa Android)"}) {
            JsonObject request = new JsonObject(); request.addProperty("PrinterName",name); request.addProperty("Command","^XA^XZ");
            assertEquals(400,api.handle("POST","/PrintGlsViaNetwork",request.toString()).status);
        }
        assertTrue(sent.isEmpty());
    }
    @Test public void rawPdfIsRejectedBeforeThermalQueueEvenWithZebraName() {
        JsonObject body = new JsonObject(); body.addProperty("PrinterName", config.alias);
        body.addProperty("Command", "%PDF-1.4\n%%EOF");
        assertEquals(400, api.handle("POST", "/PrintGlsViaNetwork", body.toString()).status);
        assertTrue(sent.isEmpty());
        try { new BridgeConfig(config.host, BridgeConfig.A4_PRINTER,9100,1412,1443); fail("Reserved A4 name accepted as Zebra"); }
        catch (IllegalArgumentException expected) { }
    }
    @Test public void originAndEndpointPolicyRejectSpoofing() {
        assertTrue(OriginPolicy.isGls("https://weblabeling.gls-italy.com/Login.aspx"));
        assertFalse(OriginPolicy.isGls("https://weblabeling.gls-italy.com.attacker.test/"));
        assertFalse(OriginPolicy.isGls("https://weblabeling.gls-italy.com:8443/"));
        assertFalse(OriginPolicy.isGls("http://weblabeling.gls-italy.com/"));
        assertTrue(OriginPolicy.isLocalApi("https://127.0.0.1:1443/PrintGlsViaNetwork"));
        assertFalse(OriginPolicy.isLocalApi("https://127.0.0.1:1443/unrelated"));
        assertFalse(OriginPolicy.isLocalApi("http://127.0.0.1.attacker.test/GetInfo"));
    }
    @Test public void filesSupportLegacyEnvelopeAndPreventTraversal() throws Exception {
        File root = Files.createTempDirectory("labelbridge-test").toFile();
        BridgeApi fileApi = new BridgeApi(() -> config, null, new PrivateFiles(root), "test");
        String json = "{\"FilePath\":\"/LabelBridge/test.txt\",\"FileContent\":\"aGVsbG8=\"}";
        String encoded = new StringBuilder(Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8))).reverse().toString();
        assertEquals(200, fileApi.handle("POST", "/WriteFile", encoded).status);
        assertEquals("hello", new String(Files.readAllBytes(new File(root, "test.txt").toPath()), StandardCharsets.UTF_8));
        assertEquals(400, fileApi.handle("POST", "/DeleteFile", "{\"FilePath\":\"../../outside\"}").status);
        fileApi.handle("POST", "/DeleteFile", "{\"FilePath\":\"/LabelBridge/test.txt\"}");
        assertFalse(new File(root, "test.txt").exists()); assertTrue(root.delete());
    }
    private String exchange(int port, String request) throws Exception {
        try (Socket socket = new Socket("127.0.0.1", port)) {
            socket.setSoTimeout(3000); socket.getOutputStream().write(request.getBytes(StandardCharsets.US_ASCII));
            ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] b = new byte[1024]; int n;
            while ((n = socket.getInputStream().read(b)) != -1) out.write(b, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
    @Test public void httpHandlesCorsChunkedAndRejectsOtherOrigins() throws Exception {
        ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")); int port = socket.getLocalPort();
        try (LocalHttpServer server = new LocalHttpServer(socket, api)) {
            server.start();
            String ok = exchange(port, "POST /IsRunning HTTP/1.1\r\nHost: localhost:" + port + "\r\nOrigin: https://weblabeling.gls-italy.com\r\nTransfer-Encoding: chunked\r\n\r\n2\r\n{}\r\n0\r\n\r\n");
            assertTrue(ok.startsWith("HTTP/1.1 200")); assertTrue(ok.contains("\"IsRunning\":true"));
            assertTrue(ok.contains("Access-Control-Allow-Origin: https://weblabeling.gls-italy.com"));
            String denied = exchange(port, "POST /IsRunning HTTP/1.1\r\nHost: localhost\r\nOrigin: https://other.test\r\nContent-Length: 0\r\n\r\n");
            assertTrue(denied.startsWith("HTTP/1.1 403")); assertFalse(denied.contains("Access-Control-Allow-Origin"));
            assertTrue(exchange(port, "OPTIONS /IsRunning HTTP/1.1\r\nHost: localhost\r\nOrigin: https://weblabeling.gls-italy.com\r\n\r\n").startsWith("HTTP/1.1 204"));
        }
    }
}
