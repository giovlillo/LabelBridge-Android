package local.wlcs;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Supplier;

/** Original WLCS wire names, with Android storage and print implementations supplied by the app. */
public final class BridgeApi {
    public static final int MAX_BODY = 10 * 1024 * 1024;
    public interface Printing {
        String commands(List<String> commands, int pauseMs, boolean legacyBytes, BridgeConfig config);
    }
    public interface Files { JsonObject call(String path, JsonObject parameters) throws Exception; }
    private final Supplier<BridgeConfig> config;
    private final Printing printing;
    private final Files files;
    private final String machineName;
    private final Supplier<List<String>> discoveredPrinters;
    private final Gson gson = new GsonBuilder().serializeNulls().create();
    public BridgeApi(Supplier<BridgeConfig> config, Printing printing, Files files, String machineName) {
        this(config, printing, files, machineName, Collections::emptyList);
    }
    public BridgeApi(Supplier<BridgeConfig> config, Printing printing, Files files, String machineName,
                     Supplier<List<String>> discoveredPrinters) {
        this.config = config; this.printing = printing; this.files = files; this.machineName = machineName;
        this.discoveredPrinters = discoveredPrinters;
    }
    public static JsonObject base() {
        JsonObject r = new JsonObject();
        r.add("Exception", JsonNull.INSTANCE); r.add("OperationStatus", JsonNull.INSTANCE);
        r.add("OperationStatusDescription", JsonNull.INSTANCE); return r;
    }
    public ApiResponse handle(String method, String route, String body) {
        String path = OriginPolicy.normalizePath(route);
        if (!("POST".equals(method) || "GET".equals(method) && (path.equals("/") || path.equals("/getinfo"))))
            return error(405, "Metodo non supportato");
        if (body != null && body.length() > MAX_BODY) return error(413, "Richiesta troppo grande");
        try {
            JsonObject r = base();
            if (path.equals("/")) return new ApiResponse(200, "application/json; charset=utf-8", "\"WLCS\"");
            if (path.equals("/isrunning")) r.addProperty("IsRunning", true);
            else if (path.equals("/getinfo")) {
                // These values match the recovered compatibility contract, not the app's branding.
                r.addProperty("Name", "WLCS"); r.addProperty("Description", "WLCS");
                r.addProperty("Version", "1.5.0"); r.addProperty("Company", "GLS Italy");
            } else if (path.equals("/getmachinename")) r.addProperty("Name", machineName);
            else if (path.equals("/getprinterslist")) {
                JsonArray names = new JsonArray();
                for (String name : PrinterNames.list(config.get().alias, discoveredPrinters.get())) names.add(name);
                r.add("PrinterNames", names);
            } else if (path.startsWith("/print")) {
                if (path.equals("/printpdf")) return error(501, "Per stampare PDF su A4 usa GLS nel browser integrato e il servizio di stampa Android. Per la Zebra scegli Etichettatrici ZPL → Usa LAN.");
                JsonObject p = parse(body); BridgeConfig c = config.get();
                if (p.has("PrinterName") && !p.get("PrinterName").isJsonNull()) {
                    String destination = p.get("PrinterName").getAsString().trim();
                    if (!destination.isEmpty() && !destination.equalsIgnoreCase(c.alias) && !destination.equalsIgnoreCase(c.host))
                        throw new IllegalArgumentException("Per una distinta A4 genera un PDF e scegli la stampante nel pannello Android; il comando termico richiede la Zebra configurata");
                }
                {
                    List<String> commands = new ArrayList<>();
                    boolean raw = path.equals("/printglsvianetwork") || path.equals("/printglsviaserialport");
                    if (raw) commands.add(required(p, "Command"));
                    else if (path.equals("/printzplviadriver") || path.equals("/printzplviaserialport") || path.equals("/printepl")) {
                        JsonArray list = p.getAsJsonArray(path.equals("/printepl") ? "EplCommandList" : "ZplCommandList");
                        if (list == null || list.size() == 0 || list.size() > 500) throw new IllegalArgumentException("Lista comandi non valida");
                        for (JsonElement element : list) commands.add(element.getAsString());
                    } else return error(404, "Servizio sconosciuto");
                    for (String command : commands) if (command.trim().startsWith("%PDF-"))
                        throw new IllegalArgumentException("Un PDF deve essere stampato su A4 tramite Android, non inviato alla Zebra");
                    int pause = p.has("PauseBetweenPrints") && !p.get("PauseBetweenPrints").isJsonNull() ? p.get("PauseBetweenPrints").getAsInt() : 0;
                    if (pause < 0 || pause > 60000) throw new IllegalArgumentException("Pausa non valida");
                    printing.commands(Collections.unmodifiableList(commands), pause, raw, c);
                }
                // The original Gzon renderer serializes the returned Java empty string as JSON "".
                // Jobs are queued; physical completion and errors are shown in the application.
                return new ApiResponse(200, "application/json; charset=utf-8", "\"\"");
            } else if (files != null) r = files.call(path, parse(body));
            else return error(404, "Servizio sconosciuto");
            return new ApiResponse(200, "application/json; charset=utf-8", gson.toJson(r));
        } catch (JsonParseException | IllegalArgumentException | IllegalStateException e) { return error(400, e.getMessage()); }
        catch (Exception e) { return error(500, "Operazione non riuscita: " + e.getClass().getSimpleName()); }
    }
    public static JsonObject parse(String input) {
        String value = input == null ? "" : input.trim();
        if (value.isEmpty()) return new JsonObject();
        if (!value.startsWith("{")) {
            try { value = new String(Base64.getDecoder().decode(new StringBuilder(value).reverse().toString()), StandardCharsets.UTF_8); }
            catch (IllegalArgumentException e) { throw new IllegalArgumentException("Corpo richiesta non valido"); }
        }
        return JsonParser.parseString(value).getAsJsonObject();
    }
    public static String required(JsonObject p, String key) {
        if (!p.has(key) || p.get(key).isJsonNull()) throw new IllegalArgumentException("Manca " + key);
        return p.get(key).getAsString();
    }
    public ApiResponse error(int status, String message) {
        JsonObject r = base(); JsonObject error = new JsonObject(); error.addProperty("message", message);
        r.add("Exception", error); r.addProperty("OperationStatus", "ERROR"); r.addProperty("OperationStatusDescription", message);
        return new ApiResponse(status, "application/json; charset=utf-8", gson.toJson(r));
    }
}
