package it.labelbridge.android;

import com.google.gson.*;
import local.wlcs.BridgeConfig;
import org.junit.Test;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import static org.junit.Assert.*;

public class A4PrintRequestTest {
    private final byte[] pdf = "%PDF-1.4\nDistinta A4\n%%EOF".getBytes(StandardCharsets.UTF_8);
    private JsonObject request(String printer, int count) {
        JsonObject request = new JsonObject(); request.addProperty("PrinterName",printer); JsonArray items = new JsonArray();
        for (int i=0;i<count;i++) { JsonObject item=new JsonObject();item.addProperty("PdfData",Base64.getEncoder().encodeToString(pdf));items.add(item); }
        request.add("PdfItems",items); return request;
    }
    @Test public void everySinglePdfUsesAndroidChooserRegardlessOfManufacturerOrSavedName() {
        for (String name : new String[]{BridgeConfig.A4_PRINTER,"Office Laser 2","Another manufacturer","UTAX A4 (stampa Android)",null}) {
            A4PrintRequest parsed = A4PrintRequest.parse(request(name,1).toString());
            assertTrue(parsed.openAndroidPrint); assertEquals(1,parsed.documents.size()); assertArrayEquals(pdf,parsed.documents.get(0));
        }
    }
    @Test public void genericDownloadsAndMultipleDocumentsRemainAvailableWithoutOverlappingPrintDialogs() {
        assertTrue(A4PrintRequest.parse(request("Stampa in PDF",1).toString()).openAndroidPrint);
        A4PrintRequest batch = A4PrintRequest.parse(request(BridgeConfig.A4_PRINTER,2).toString());
        assertFalse(batch.openAndroidPrint); assertEquals(2,batch.documents.size());
    }
    @Test public void allDocumentsAreValidatedBeforeAnyPrintingCanBeScheduled() {
        JsonObject broken = request(BridgeConfig.A4_PRINTER,2);
        broken.getAsJsonArray("PdfItems").get(1).getAsJsonObject().addProperty("PdfData", Base64.getEncoder().encodeToString("^XA^XZ".getBytes(StandardCharsets.US_ASCII)));
        for (String body : new String[]{broken.toString(),request(BridgeConfig.A4_PRINTER,0).toString(),request(BridgeConfig.A4_PRINTER,21).toString()}) {
            try { A4PrintRequest.parse(body);fail("Invalid PDF request accepted"); }
            catch (IllegalArgumentException expected) { }
        }
    }
}
