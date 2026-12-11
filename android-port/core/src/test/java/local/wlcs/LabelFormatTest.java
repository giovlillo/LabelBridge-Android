package local.wlcs;

import org.junit.Test;
import static org.junit.Assert.*;

public class LabelFormatTest {
    private final LabelFormat standard = LabelFormat.standard();
    @Test public void convertsPhysicalSizeForBothZebraHeads() {
        assertEquals(800, standard.widthDots()); assertEquals(1200, standard.heightDots());
        LabelFormat high = new LabelFormat(100, 150, 300, true);
        assertEquals(1200, high.widthDots()); assertEquals(1800, high.heightDots());
        assertEquals(404, new LabelFormat(50.5, 25, 203, true).widthDots());
    }
    @Test public void replacesAreaInEveryLabelWithoutScalingFields() {
        String fields = "^FO100,200^BY3^BCN,80,Y,N,N^FD1234567890^FS";
        assertEquals("^XA^PW800^LL1200" + fields + "^XZ\r\n^XA^PW800^LL1200^LL1200,Y^FDsecond^FS^XZ",
                standard.apply("^XA^PW812^LL1218" + fields + "^XZ\r\n^XA^LL999,Y^FDsecond^FS^XZ"));
        assertEquals("^XA^PW800^LL1200^FDone^FS^XZ", standard.apply("^XA^FDone^FS^LL999^XZ"));
        assertEquals("^XA^PW800^LL1200^MUD^FDone^FS^XZ", standard.apply("^XA^MUD^FDone^FS^XZ"));
    }
    @Test public void preservesOpaqueFieldsCommentsAndBinaryGraphicBytes() {
        String opaque = "^FXkeep ^PW123 ^LL456 ^XA^FS^FH_^FDkeep _5EPW and ^PW42^FS";
        String binary = "^PW7^LL8^XA^XZ\u0000\u00ff";
        String graphic = "^GFB," + binary.length() + "," + binary.length() + ",1," + binary;
        assertEquals("^XA^PW800^LL1200" + opaque + graphic + "^FS^XZ",
                standard.apply("^XA" + opaque + graphic + "^FS^XZ"));
        String ascii = "^FO20,20^GFA,4,4,1,00FF00FF^FS";
        assertEquals("^XA^PW800^LL1200" + ascii + "^XZ", standard.apply("^XA" + ascii + "^XZ"));
    }
    @Test public void disabledModeAndEplKeepOriginalBytes() {
        String original = "^XA^CC!^PW123^LL234^XZ";
        assertSame(original, new LabelFormat(100, 150, 203, false).apply(original));
        String epl = "N\nq800\nQ1200,24\nA10,10,0,1,1,1,N,\"^XA^PW99\"\nP1\n";
        assertSame(epl, standard.apply(epl));
    }
    @Test public void rejectsUnsafeSyntaxAndTruncatedFormatsBeforeSending() {
        for (String zpl : new String[]{"^XA^CC!^XZ", "^XA^MUM^XZ", "^XA^JM1^XZ", "^XA^XFR:label.ZPL^FS^XZ",
                "~DUfont,99,binary^XA^XZ", "^XA^GFB,100,100,10,short", "^XA^FDmissing terminator^XZ", "^XA^XA^XZ", "^XA"}) {
            try { standard.apply(zpl); fail("Accepted: " + zpl); } catch (IllegalArgumentException expected) { }
        }
    }
    @Test public void rejectsDimensionsOutsidePrinterLimitsAndNonFiniteValues() {
        for (double width : new double[]{0, 105, Double.NaN, Double.POSITIVE_INFINITY}) {
            try { new LabelFormat(width, 150, 203, true); fail("Invalid width accepted"); } catch (IllegalArgumentException expected) { }
        }
        for (double height : new double[]{0, 992, Double.NaN}) {
            try { new LabelFormat(100, height, 203, true); fail("Invalid height accepted"); } catch (IllegalArgumentException expected) { }
        }
    }
}
