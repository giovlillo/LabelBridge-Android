package local.wlcs;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Pattern;

/** WLCS file endpoints mapped to an application-owned directory, never arbitrary OS paths. */
public final class PrivateFiles implements BridgeApi.Files {
    private final File root;
    public PrivateFiles(File root) throws IOException { this.root = root.getCanonicalFile(); if (!root.exists() && !root.mkdirs()) throw new IOException("Cartella non disponibile"); }
    private File resolve(String path) throws IOException {
        String relative = path.replace('\\', '/');
        if (relative.startsWith("/LabelBridge")) relative = relative.substring(12);
        while (relative.startsWith("/")) relative = relative.substring(1);
        if (relative.matches("^[A-Za-z]:.*")) throw new IllegalArgumentException("Scegli la cartella LabelBridge sul tablet");
        File file = new File(root, relative).getCanonicalFile();
        if (!file.equals(root) && !file.getPath().startsWith(root.getPath() + File.separator)) throw new IllegalArgumentException("Percorso non consentito");
        return file;
    }
    @Override public synchronized JsonObject call(String path, JsonObject p) throws Exception {
        JsonObject r = BridgeApi.base();
        if (path.equals("/selectdirectory")) { r.addProperty("Path", "/LabelBridge"); return r; }
        if (path.equals("/writefile")) {
            File file = resolve(BridgeApi.required(p, "FilePath"));
            byte[] content = Base64.getDecoder().decode(BridgeApi.required(p, "FileContent"));
            if (content.length > BridgeApi.MAX_BODY) throw new IllegalArgumentException("File troppo grande");
            ensureParent(file); Files.write(file.toPath(), content); r.addProperty("Written", true);
        } else if (path.equals("/deletefile")) {
            File file = resolve(BridgeApi.required(p, "FilePath")); r.addProperty("Deleted", file.isFile() && file.delete());
        } else if (path.equals("/getonefilefromdirectory")) {
            r.addProperty("Name", ""); r.addProperty("Path", ""); r.addProperty("Content", "");
            File directory = resolve(BridgeApi.required(p, "DirectoryPath")); File[] list = directory.listFiles();
            List<String> extensions = strings(p, "AllowedExtensions"), filters = strings(p, "FileNameFilters");
            if (list != null) for (File file : list) {
                if (!file.isFile() || file.length() > BridgeApi.MAX_BODY) continue;
                String name = file.getName().toLowerCase(Locale.ROOT);
                String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : "";
                if (!extensions.isEmpty() && !extensions.contains(extension)) continue;
                if (!filters.isEmpty() && filters.stream().noneMatch(f -> Pattern.matches(f, name))) continue;
                r.addProperty("Name", file.getName()); r.addProperty("Path", "/LabelBridge/" + root.toPath().relativize(file.toPath()).toString().replace('\\', '/'));
                r.addProperty("Content", Base64.getEncoder().encodeToString(Files.readAllBytes(file.toPath()))); break;
            }
        } else if (path.equals("/writelog")) {
            File file = resolve(BridgeApi.required(p, "FilePath")); ensureParent(file);
            String row = BridgeApi.required(p, "RowNumber"), message = BridgeApi.required(p, "Message");
            if (file.exists() && file.length() > BridgeApi.MAX_BODY) throw new IllegalArgumentException("Log troppo grande");
            try (Writer out = new OutputStreamWriter(new FileOutputStream(file, true), StandardCharsets.UTF_8)) {
                out.write("Riga " + row + " non processata. ----> MOTIVAZIONE: " + message + "\n");
            }
            r.addProperty("Written", true);
        } else if (path.equals("/writebarcodefile")) {
            File directory = resolve(BridgeApi.required(p, "DirectoryPath"));
            String number = BridgeApi.required(p, "NumeroSpedizione");
            if (!number.matches("[A-Za-z0-9_-]{1,100}")) throw new IllegalArgumentException("Numero spedizione non valido");
            File file = new File(directory, number + ".txt"); ensureParent(file);
            String barcode = BridgeApi.required(p, "Barcode"), bda = BridgeApi.required(p, "Bda"), reference = BridgeApi.required(p, "RiferimentoCliente");
            int count = p.get("NumeroColli").getAsInt();
            if (count < 1 || count > 10000 || barcode.length() < 13) throw new IllegalArgumentException("Dati barcode non validi");
            try (Writer out = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
                for (int i = 0; i < count; i++) {
                    String item = barcode.substring(0, 11) + String.format(Locale.ROOT, "%02d", i) + barcode.substring(13);
                    out.write(String.format(Locale.ROOT, "%-18s%-11s%-80s\n", clip(item, 18), clip(bda, 11), clip(reference, 80)));
                }
            }
            r.addProperty("Written", true);
        } else throw new IllegalArgumentException("Servizio sconosciuto");
        return r;
    }
    private static void ensureParent(File file) throws IOException {
        File parent = file.getParentFile(); if (parent != null && !parent.exists() && !parent.mkdirs()) throw new IOException("Cartella non disponibile");
    }
    private static String clip(String value, int length) { return value.substring(0, Math.min(value.length(), length)); }
    private static List<String> strings(JsonObject p, String name) {
        List<String> values = new ArrayList<>();
        if (p.has(name) && p.get(name).isJsonArray()) for (JsonElement v : p.getAsJsonArray(name)) values.add(v.getAsString().toLowerCase(Locale.ROOT));
        return values;
    }
}
