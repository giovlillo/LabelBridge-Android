package local.wlcs;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class PrinterNamesTest {
    @Test public void advertisedNamesAreCleanedDeduplicatedAndBoundedWithChooserAlwaysAvailable() {
        List<String> input = new ArrayList<>(Arrays.asList(null,"", "\t", "printer\nforged", "UTAX A4 (stampa Android)", " Office A4 ", "office a4", "ZEBRA"));
        for (int i=0;i<100;i++) input.add("Printer " + i);
        List<String> names = PrinterNames.list("Zebra",input);
        assertEquals(65,names.size()); assertEquals("Office A4",names.get(1));
        assertEquals(BridgeConfig.A4_PRINTER,names.get(names.size()-1));
        assertFalse(names.contains("UTAX A4 (stampa Android)"));
        assertFalse(names.contains("printer\nforged"));
        assertEquals(1,names.stream().filter(n -> n.equalsIgnoreCase("Zebra")).count());
        try { names.add("fake"); fail("Mutable discovery snapshot"); } catch (UnsupportedOperationException expected) { }
    }
}
