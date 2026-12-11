package local.wlcs;

/** Physical ZD421 print area. Zebra heads use 8 or 12 dots/mm for nominal 203/300 dpi. */
public final class LabelFormat {
    public final double widthMm, heightMm;
    public final int dpi;
    public final boolean enabled;
    public final boolean autoFit;
    public final double marginMm;
    public LabelFormat(double widthMm, double heightMm, int dpi, boolean enabled) {
        this(widthMm, heightMm, dpi, enabled, false, 2);
    }
    public LabelFormat(double widthMm, double heightMm, int dpi, boolean enabled, boolean autoFit, double marginMm) {
        if (!Double.isFinite(widthMm) || widthMm < 1 || widthMm > 104)
            throw new IllegalArgumentException("Larghezza etichetta: inserisci un valore tra 1 e 104 mm (area stampabile ZD421)");
        if (!Double.isFinite(heightMm) || heightMm < 1 || heightMm > 991)
            throw new IllegalArgumentException("Altezza etichetta: inserisci un valore tra 1 e 991 mm");
        if (dpi != 203 && dpi != 300) throw new IllegalArgumentException("Seleziona 203 o 300 dpi");
        if (!Double.isFinite(marginMm) || marginMm < 0 || marginMm > 10 || marginMm * 2 >= Math.min(widthMm, heightMm))
            throw new IllegalArgumentException("Margine: inserisci da 0 a 10 mm, inferiore a metà etichetta");
        this.widthMm = widthMm; this.heightMm = heightMm; this.dpi = dpi; this.enabled = enabled;
        this.autoFit = enabled && autoFit; this.marginMm = marginMm;
    }
    public static LabelFormat standard() { return new LabelFormat(100, 150, 203, true); }
    public int widthDots() { return (int) Math.round(widthMm * (dpi == 203 ? 8 : 12)); }
    public int heightDots() { return (int) Math.round(heightMm * (dpi == 203 ? 8 : 12)); }
    public int marginDots() { return (int) Math.round(marginMm * (dpi == 203 ? 8 : 12)); }
    public String commands() { return "^PW" + widthDots() + "^LL" + heightDots(); }

    /** Sets only PW/LL in each standard ZPL format. Does not scale fields, images or barcodes.
     * Field data/comments and length-delimited binary graphic payloads remain untouched.
     * Non-ZPL jobs (e.g. EPL) pass through. Unsupported syntax fails before any bytes are sent.
     */
    public String apply(String input) {
        if (input == null) throw new IllegalArgumentException("Comandi di stampa mancanti");
        if (!enabled) return input;
        if (autoFit) input = ZplFit.apply(input, this);
        String leading = input.trim();
        if (!leading.startsWith("^") && !leading.startsWith("~")) return input;
        StringBuilder output = new StringBuilder(input.length() + 64);
        boolean format = false, found = false;
        for (int i = 0; i < input.length();) {
            char prefix = input.charAt(i);
            if ((prefix != '^' && prefix != '~') || i + 2 >= input.length()) { output.append(prefix); i++; continue; }
            String code = input.substring(i + 1, i + 3);
            if (prefix == '^' && code.equals("MU")) {
                int end = i + 3;
                while (end < input.length() && input.charAt(end) != '^' && input.charAt(end) != '~') end++;
                if (!input.substring(i + 3, end).trim().equals("D")) throw unsupported();
                output.append(input, i, end); i = end; continue;
            }
            if (code.equals("CC") || code.equals("CT") || code.equals("CD") || code.equals("JM")
                    || code.equals("DF") || code.equals("XF") || (prefix == '~' && code.startsWith("D") && !code.equals("DG")))
                throw unsupported();
            if (prefix == '^' && (code.equals("FD") || code.equals("FV") || code.equals("FX") || code.equals("SN"))) {
                int end = input.indexOf("^FS", i + 3);
                if (end < 0) throw unsupported();
                output.append(input, i, end + 3); i = end + 3; continue;
            }
            if (prefix == '^' && code.equals("GF")) {
                int start = i + 3, comma = start;
                for (int n = 0; n < 4; n++) {
                    comma = input.indexOf(',', comma);
                    if (comma < 0) throw unsupported();
                    comma++;
                }
                char compression = start < input.length() ? Character.toUpperCase(input.charAt(start)) : 'A';
                if (compression == 'B' || compression == 'C') {
                    int first = input.indexOf(',', start), second = input.indexOf(',', first + 1);
                    int count;
                    try { count = Integer.parseInt(input.substring(first + 1, second).trim()); }
                    catch (RuntimeException e) { throw unsupported(); }
                    if (count < 1 || count > input.length() - comma) throw unsupported();
                    output.append(input, i, comma + count); i = comma + count; continue;
                }
                if (compression != 'A' && compression != ',') throw unsupported();
                output.append(input, i, comma); i = comma; continue;
            }
            if (prefix == '^' && code.equals("XA")) {
                if (format) throw unsupported();
                format = true; found = true; output.append("^XA");
                if (autoFit) output.append("^MUD");
                output.append(commands()); i += 3; continue;
            }
            if (prefix == '^' && code.equals("XZ")) {
                if (!format) throw unsupported();
                format = false;
            }
            if (format && prefix == '^' && (code.equals("PW") || code.equals("LL"))) {
                // Replace area commands at token boundaries, never by regex over graphic/data bytes.
                int end = i + 3;
                while (end < input.length() && input.charAt(end) != '^' && input.charAt(end) != '~') end++;
                if (code.equals("LL")) {
                    String parameters = input.substring(i + 3, end); int comma = parameters.indexOf(',');
                    if (comma >= 0) {
                        String media = parameters.substring(comma + 1).trim();
                        if (!media.isEmpty()) {
                            if (!media.equals("Y") && !media.equals("N")) throw unsupported();
                            // Preserve the site's media applicability flag (Link-OS 6.7+).
                            output.append("^LL").append(heightDots()).append(',').append(media);
                        }
                    }
                }
                i = end; continue;
            }
            output.append(input, i, i + 3); i += 3;
        }
        if (format) throw unsupported();
        return found ? output.toString() : input;
    }
    private static IllegalArgumentException unsupported() {
        return new IllegalArgumentException("Questo ZPL usa una sintassi non gestita dal formato personalizzato. Disattiva Applica dimensioni allo ZPL per inviarlo originale.");
    }
}
