package it.labelbridge.android;

import com.google.gson.*;
import java.util.*;
import local.wlcs.BridgeApi;

/** Validate the complete WLCS PDF request before saving/printing any document. */
final class A4PrintRequest {
    final List<byte[]> documents;
    final boolean openAndroidPrint;
    private A4PrintRequest(List<byte[]> documents, boolean direct) {
        this.documents = Collections.unmodifiableList(documents); this.openAndroidPrint = direct;
    }
    static A4PrintRequest parse(String body) {
        JsonObject request = BridgeApi.parse(body);
        JsonArray items = request.getAsJsonArray("PdfItems");
        if (items == null || items.size() == 0 || items.size() > 20) throw new IllegalArgumentException("Elenco PDF non valido");
        List<byte[]> documents = new ArrayList<>(); int total = 0;
        for (JsonElement item : items) {
            byte[] pdf = BrowserActivity.decodePdf(BridgeApi.required(item.getAsJsonObject(), "PdfData"));
            total += pdf.length;
            if (total > BridgeApi.MAX_BODY) throw new IllegalArgumentException("Documenti oltre 10 MB");
            documents.add(pdf);
        }
        boolean direct = documents.size() == 1;
        // Multiple PDFs remain in Documents A4 rather than opening concurrent
        // Android print dialogs that could replace each other.
        return new A4PrintRequest(documents, direct);
    }
}
