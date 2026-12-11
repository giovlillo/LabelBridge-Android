package local.wlcs;

import org.junit.Test;
import java.io.*;
import java.util.*;
import java.util.zip.DeflaterOutputStream;
import static org.junit.Assert.*;

public class ZplFitTest {
    private final LabelFormat fit = new LabelFormat(100, 150, 203, true, true, 2);
    private String sample() {
        return "^XA\r\n^CI28^LH0,0^FO4,417^GB804,378,4^FS^FO4,2^GB428,52,4^FS"
                + "^FO680,16^A0,36,34^FD01/01/30\r\n^FS"
                + "^FO50,435^BY3^BCN,235,N,N,N,A^FVTC123456789010V101^FS"
                + "^FO585,195^BXN,4,200^FV" + "0123456789 ABCDEFGHIJ ".repeat(10) + "^FS^XZ";
    }
    @Test public void nativeFrameFitsInsidePaperWithSafetyMargins() {
        String result = fit.apply(sample());
        // Source edge 4+804=808, beyond the 800-dot paper. Target 16+768=784.
        assertTrue(result.contains("^FO20,433^GB764,378,4"));
        assertTrue(result.contains("^PW800^LL1200"));
        assertTrue(result.contains("^LH0,0^LS0^LT0"));
        assertTrue(result.contains("^FO662,32^A0,36,32"));
    }
    @Test public void barcodePayloadsRemainByteForByteAndModulesAreNativeIntegers() {
        String result = fit.apply(sample());
        assertTrue(result.contains("^BY3^BCN,235,N,N,N,A^FVTC123456789010V101^FS"));
        assertTrue(result.contains("^BXN,4,200^FV" + "0123456789 ABCDEFGHIJ ".repeat(10) + "^FS"));
        assertTrue(result.contains("^FD01/01/30\r\n^FS"));
    }
    @Test public void supportsLogoRunLengthGraphicsAndRowRepeats() {
        ZplFit.Graphic image = ZplFit.Graphic.decode("A,6,6,2,FF00:,");
        assertArrayEquals(new byte[]{(byte)255,0,(byte)255,0,0,0}, image.bits);
        assertArrayEquals(new byte[]{(byte)255,0}, ZplFit.Graphic.decode("A,2,2,1,!,").bits);
    }
    @Test public void scalesPackedGraphicsAndKeepsWhitePadding() {
        ZplFit.Graphic image = ZplFit.Graphic.decode("A,2,2,1,FFFF");
        ZplFit.Graphic resized = image.resize(.5, .5);
        assertEquals(4, resized.width); assertEquals(1, resized.height);
        assertArrayEquals(new byte[]{(byte)0xf0}, resized.bits);
        assertEquals("^GFA,1,1,1,F0", resized.zpl());
    }
    private String compressed(byte[] pixels, int stride) throws IOException {
        ByteArrayOutputStream packed = new ByteArrayOutputStream();
        try (DeflaterOutputStream out = new DeflaterOutputStream(packed)) { out.write(pixels); }
        String encoded = Base64.getEncoder().encodeToString(packed.toByteArray()); int crc = 0;
        for (int i = 0; i < encoded.length(); i++) {
            crc ^= encoded.charAt(i) << 8;
            for (int j = 0; j < 8; j++) crc = ((crc & 0x8000) != 0 ? crc << 1 ^ 0x1021 : crc << 1) & 65535;
        }
        return "A," + pixels.length + "," + pixels.length + "," + stride + ",:Z64:" + encoded + ":" + String.format(Locale.ROOT, "%04X", crc);
    }
    @Test public void decodesZ64WithCheckedCrcAndRejectsTruncatedData() throws Exception {
        byte[] pixels = new byte[]{0, (byte)255, 0x55, (byte)0xaa};
        String source = compressed(pixels, 2);
        assertArrayEquals(pixels, ZplFit.Graphic.decode(source).bits);
        try { ZplFit.Graphic.decode(source.substring(0, source.length() - 4) + "FFFF"); fail("Invalid CRC accepted"); }
        catch (IllegalArgumentException expected) { }
        try { ZplFit.Graphic.decode("A,4,4,2,00FF"); fail("Short image accepted"); }
        catch (IllegalArgumentException expected) { }
    }
    @Test public void rasterLabelsKeepAspectRatioAndMultipleFormatsAreHandled() throws Exception {
        byte[] pixels = new byte[100 * 1200]; String source = "^XA^MUD^FO0,0^GF" + compressed(pixels, 100) + "^XZ";
        String result = fit.apply(source + source);
        assertEquals(2, result.split("\\^XA", -1).length - 1);
        assertTrue(result.contains("^FO16,16^GFA,110592,110592,96,")); // 800×1200 -> 768×1152
    }
    @Test public void rejectsUnknownTransformsAndTooSmallBarcodeModules() {
        for (String source : new String[]{"^XA^FO0,0^GB804,100,2^FS^A@N,20,20,R:FONT^FDx^FS^XZ",
                "^XA^LH3,0^FO0,0^GB804,100,2^FS^XZ", "^XA^FO0,0^GB1400,100,2^FS^BXN,2,200^FDx^FS^XZ"}) {
            try { fit.apply(source); fail("Unsupported format accepted"); } catch (IllegalArgumentException expected) { }
        }
    }
    private String privacyField() {
        return "^FO4,185^AQN,10,10^FDInfo trattamento dati personali www.gls-italy.com/privacydest\r\n^FS";
    }
    @Test public void glsPrivacyStaysAtOriginalLayoutOriginAndPreservesEveryFieldInOrder() {
        String source = sample().replace("^FO585,195", privacyField() + "^FO585,195");
        // Text can extend below its surrounding box: include its full requested height.
        source = source.replace("^XZ", "^FO117,726^A0,82,55^FB480,1,0,C^FR^FDDELIVERY^FS^XZ");
        String result = fit.apply(source);
        assertTrue(result.contains("^FO20,201^A0N,18,8^FDInfo trattamento dati personali www.gls-italy.com/privacydest\r\n^FS"));
        assertTrue(result.contains("^FO572,211^BXN,4,200"));
        assertFalse(result.contains("^AQ"));
        assertFalse(result.contains("^FB768"));
        java.util.regex.Pattern fields = java.util.regex.Pattern.compile("\\^(?:FD|FV).*?\\^FS", java.util.regex.Pattern.DOTALL);
        java.util.regex.Matcher before = fields.matcher(source), after = fields.matcher(result);
        while (before.find()) { assertTrue(after.find()); assertEquals(before.group(), after.group()); }
        assertFalse(after.find());
    }
    @Test public void privacyFitsBeforeMatrixWithoutMovingFieldsOrAddingLines() {
        String source = sample().replace("^FO585,195", privacyField() + "^FO585,195");
        for (LabelFormat format : new LabelFormat[]{fit, new LabelFormat(90,110,203,true,true,2),
                new LabelFormat(100,150,300,true,true,2)}) {
            String result = format.apply(source);
            java.util.regex.Matcher privacy = java.util.regex.Pattern.compile("\\^FO(\\d+),(\\d+)\\^A0N,(\\d+),(\\d+)\\^FDInfo trattamento").matcher(result);
            java.util.regex.Matcher matrix = java.util.regex.Pattern.compile("\\^FO(\\d+),(\\d+)\\^BXN").matcher(result);
            assertTrue(privacy.find()); assertTrue(matrix.find());
            int x = Integer.parseInt(privacy.group(1)), y = Integer.parseInt(privacy.group(2));
            int width = Integer.parseInt(privacy.group(4));
            int textLength = "Info trattamento dati personali www.gls-italy.com/privacydest".length();
            assertTrue(x + textLength * width <= Integer.parseInt(matrix.group(1)) - 4);
            java.util.regex.Matcher origins = java.util.regex.Pattern.compile("\\^FO\\d+,\\d+").matcher(source);
            java.util.regex.Matcher fittedOrigins = java.util.regex.Pattern.compile("\\^FO\\d+,\\d+").matcher(result);
            double sx = Math.min(1, (format.widthDots() - 2.0 * format.marginDots()) / 808);
            while (origins.find()) {
                assertTrue(fittedOrigins.find());
                String[] p = origins.group().substring(3).split(",");
                assertEquals("^FO" + (format.marginDots() + Math.round(Integer.parseInt(p[0]) * sx))
                        + "," + (format.marginDots() + Integer.parseInt(p[1])), fittedOrigins.group());
            }
            assertFalse(fittedOrigins.find()); assertTrue(y < Integer.parseInt(matrix.group(2)));
            assertFalse(result.contains("^FB"));
        }
    }
    @Test public void similarLookingFieldsAreNotRelocatedOrRewritten() {
        for (String changed : new String[]{privacyField().replace("4,185", "4,184"),
                privacyField().replace("privacydest", "another"), privacyField().replace("N,10,10", "N,20,20")}) {
            String result = fit.apply(sample().replace("^FO585,195", changed + "^FO585,195"));
            assertTrue(result.contains("^AQ"));
            assertFalse(result.contains("^FB768,3,2,L,0"));
        }
    }
    @Test public void dataMatrixQuantizationUsesNearestWholeDotsAndNeverEnlargesModule() {
        assertTrue(fit.apply(sample()).contains("^BXN,4,200"));
        assertTrue(new LabelFormat(90,150,203,true,true,2).apply(sample()).contains("^BXN,3,200"));
        assertTrue(new LabelFormat(104,150,203,true,true,0).apply(sample()).contains("^BXN,4,200"));
    }
    @Test public void oldModesStillPassOriginalDataAndDisabledFitKeepsOldLayout() {
        String epl = "N\nq800\nP1\n"; assertSame(epl, fit.apply(epl));
        assertEquals("^XA^PW800^LL1200^FO4,417^GB804,378,4^FS^XZ",
                new LabelFormat(100,150,203,true).apply("^XA^FO4,417^GB804,378,4^FS^XZ"));
        String original = sample(); assertSame(original, new LabelFormat(100,150,203,false,true,2).apply(original));
    }
}
