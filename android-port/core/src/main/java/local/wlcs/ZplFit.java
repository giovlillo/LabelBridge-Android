package local.wlcs;

import java.io.*;
import java.util.*;
import java.util.zip.InflaterInputStream;

/** Fits the observed GLS native layout and ASCII/Z64 graphics. Field data is opaque.
 * Width and height shrink only when needed; native barcode modules stay integral.
 * Unknown commands fail before transmission instead of silently producing a partial label.
 */
public final class ZplFit {
    private ZplFit() { }
    private static final Set<String> SUPPORTED = new HashSet<>(Arrays.asList(
            "XA", "XZ", "FO", "LH", "LS", "LT", "MU", "CI", "PW", "LL", "FS", "FD", "FV", "FX",
            "GB", "GF", "FB", "FR", "BY", "BC", "BX", "PQ", "A0", "AD", "AQ"));
    static final class Token {
        final String code, p;
        Token(String code, String p) { this.code = code; this.p = p; }
        String[] args() { return p.trim().split(",", -1); }
        String raw() { return "^" + code + p; }
    }
    private static List<Token> tokens(String input) {
        List<Token> result = new ArrayList<>(); int at = 0;
        while (at < input.length()) {
            if (Character.isWhitespace(input.charAt(at))) { at++; continue; }
            if (input.charAt(at) != '^' || at + 2 >= input.length()) throw unsupported("sintassi");
            String code = input.substring(at + 1, at + 3);
            if (!SUPPORTED.contains(code)) throw unsupported(code);
            int end;
            if (code.equals("FD") || code.equals("FV") || code.equals("FX")) {
                end = input.indexOf("^FS", at + 3); if (end < 0) throw unsupported("campo incompleto");
            } else {
                end = at + 3;
                while (end < input.length() && input.charAt(end) != '^' && input.charAt(end) != '~') end++;
            }
            result.add(new Token(code, input.substring(at + 3, end))); at = end;
        }
        return result;
    }
    public static String apply(String input, LabelFormat format) {
        if (!input.trim().startsWith("^")) return input; // EPL and other raw languages keep their own format.
        List<Token> parsed = tokens(input); List<Token> block = null; StringBuilder out = new StringBuilder();
        for (Token token : parsed) {
            if (token.code.equals("XA")) {
                if (block != null) throw unsupported("XA annidato"); block = new ArrayList<>();
            } else if (token.code.equals("XZ")) {
                if (block == null) throw unsupported("XZ"); out.append(fit(block, format)); block = null;
            } else {
                if (block == null) throw unsupported("comandi fuori etichetta"); block.add(token);
            }
        }
        if (block != null || out.length() == 0) throw unsupported("etichetta incompleta");
        return out.toString();
    }
    private static String fit(List<Token> tokens, LabelFormat format) {
        int x = 0, y = 0, right = 0, bottom = 0, graphics = 0, textHeight = 0;
        boolean nativeFields = false; Map<Token, Graphic> images = new IdentityHashMap<>();
        // Only the observed GLS privacy field is resized in place. Its bitmap font
        // cannot be made narrower reliably with a fractional change to ^AQ.
        Privacy privacy = Privacy.find(tokens);
        for (Token t : tokens) {
            String[] a = t.args();
            switch (t.code) {
                case "FO": x = number(a, 0); y = number(a, 1); if (a.length > 2 && number(a, 2) != 0) throw unsupported("FO giustificato"); break;
                case "LH": if (number(a, 0) != 0 || number(a, 1) != 0) throw unsupported("LH non nullo"); break;
                case "LS": case "LT": if (number(a, 0) != 0) throw unsupported(t.code + " non nullo"); break;
                case "MU": if (!t.p.trim().equals("D")) throw unsupported("unità diverse dai punti"); break;
                case "GB":
                    right = Math.max(right, x + number(a, 0)); bottom = Math.max(bottom, y + number(a, 1));
                    nativeFields = true; break;
                case "GF":
                    Graphic image = Graphic.decode(t.p); images.put(t, image); graphics++;
                    right = Math.max(right, x + image.width); bottom = Math.max(bottom, y + image.height); break;
                case "A0": case "AD": case "AQ":
                    textHeight = Math.max(t.code.equals("AQ") ? 28 : t.code.equals("AD") ? 18 : 1, number(a, 1)); break;
                case "FD": case "FV":
                    bottom = Math.max(bottom, y + textHeight); nativeFields = true; break;
                case "BC": case "BX": nativeFields = true; break;
                default: break;
            }
        }
        if (right < 1 || bottom < 1) throw unsupported("dimensioni del layout non rilevabili");
        int margin = format.marginDots();
        double sx = Math.min(1, (format.widthDots() - 2.0 * margin) / right);
        double sy = Math.min(1, (format.heightDots() - 2.0 * margin) / bottom);
        // A complete raster label keeps its aspect ratio. Native layout fits each axis,
        // keeping the original vertical layout when there is already enough paper.
        if (!nativeFields && graphics == 1) sx = sy = Math.min(sx, sy);
        if (sx < 0.5 || sy < 0.5) throw unsupported("riduzione superiore al 50%");
        StringBuilder out = new StringBuilder("^XA^MUD^LH0,0^LS0^LT0");
        for (Token t : tokens) {
            if (privacy != null && t == privacy.font) {
                out.append(privacy.fontCommand(sx, sy));
                continue;
            }
            String[] a = t.args();
            switch (t.code) {
                case "LH": case "LS": case "LT": case "MU": case "PW": case "LL": break;
                case "FO":
                    out.append("^FO").append(margin + scaled(number(a, 0), sx, false)).append(',')
                            .append(margin + scaled(number(a, 1), sy, false)); break;
                case "GB":
                    a[0] = "" + scaled(number(a, 0), sx, false); a[1] = "" + scaled(number(a, 1), sy, false);
                    if (a.length > 2 && !a[2].trim().isEmpty()) a[2] = "" + scaled(number(a, 2), Math.min(sx, sy), true);
                    out.append("^GB").append(join(a)); break;
                case "A0": case "AD": case "AQ":
                    if (a.length != 3 || !a[0].isEmpty() && !a[0].equals("N")) throw unsupported("font ruotato o implicito");
                    a[1] = "" + scaled(number(a, 1), sy, true); a[2] = "" + scaled(number(a, 2), sx, true);
                    out.append('^').append(t.code).append(join(a)); break;
                case "FB":
                    a[0] = "" + scaled(number(a, 0), sx, true);
                    if (a.length > 2 && !a[2].trim().isEmpty()) a[2] = "" + scaled(number(a, 2), sy, false);
                    if (a.length > 4 && !a[4].trim().isEmpty()) a[4] = "" + scaled(number(a, 4), sx, false);
                    out.append("^FB").append(join(a)); break;
                case "BY":
                    // Round to native whole-dot modules. Do not resample the encoded bars.
                    int module = number(a, 0), fitted = scaled(module, sx, true);
                    if (module >= 2 && fitted < 2) throw unsupported("modulo barcode troppo piccolo");
                    a[0] = "" + fitted;
                    if (a.length > 2 && !a[2].trim().isEmpty()) a[2] = "" + scaled(number(a, 2), sy, true);
                    out.append("^BY").append(join(a)); break;
                case "BC":
                    if (a.length < 2 || !a[0].equals("N")) throw unsupported("BC ruotato o implicito");
                    a[1] = "" + scaled(number(a, 1), sy, true); out.append("^BC").append(join(a)); break;
                case "BX":
                    if (!a[0].equals("N") || a.length < 3 || !a[2].equals("200")) throw unsupported("BX diverso da ECC200 normale");
                    // A 5% layout reduction must not become a 25% barcode reduction:
                    // 4 * .95 rounds to 4 whole-dot cells, rather than flooring to 3.
                    int cell = number(a, 1), resized = scaled(cell, Math.min(sx, sy), true);
                    if (resized < 2) throw unsupported("modulo Data Matrix troppo piccolo");
                    a[1] = "" + resized; out.append("^BX").append(join(a)); break;
                case "GF":
                    Graphic image = images.get(t); out.append(image.resize(sx, sy).zpl()); break;
                case "FX": case "CI": case "FS": case "FR": case "PQ": case "FD": case "FV": out.append(t.raw()); break;
                default: throw unsupported(t.code);
            }
        }
        return out.append("^XZ").toString();
    }
    private static final class Privacy {
        static final String TEXT = "Info trattamento dati personali www.gls-italy.com/privacydest";
        final Token font;
        Privacy(Token font) { this.font = font; }
        String fontCommand(double sx, double sy) {
            // Keep the original field origin, field order and single-line data.
            // Budget every character at the full scalable font block width, plus
            // one original (4-dot) Data Matrix module of clear horizontal space.
            int available = scaled(585, sx, false) - scaled(4, sx, false) - 4;
            int width = Math.min(scaled(10, sx, true), available / TEXT.length());
            int height = scaled(18, sy, true);
            if (width < 4 || height < 8) throw unsupported("spazio insufficiente per l'informativa privacy");
            return "^A0N," + height + "," + width;
        }
        static Privacy find(List<Token> tokens) {
            Token origin = null, font = null; boolean other = false;
            Privacy result = null; boolean matrix = false;
            for (Token t : tokens) {
                if (t.code.equals("FO")) { origin = t; font = null; other = false; }
                else if (t.code.equals("AQ")) font = t;
                else if (t.code.equals("FS")) { origin = null; font = null; }
                else if (t.code.equals("BX") && origin != null && origin.p.trim().equals("585,195")
                        && t.p.trim().equals("N,4,200")) { matrix = true; other = true; }
                else if (t.code.equals("FD") && origin != null && font != null && !other
                        && origin.p.trim().equals("4,185") && font.p.trim().equals("N,10,10")
                        && t.p.trim().equals(TEXT)) {
                    if (result != null) throw unsupported("informativa privacy duplicata");
                    result = new Privacy(font);
                } else other = true;
            }
            return matrix ? result : null;
        }
    }
    private static int number(String[] p, int i) {
        try { int n = Integer.parseInt(p[i].trim()); if (n < 0 || n > 10000000) throw unsupported("valore fuori intervallo"); return n; }
        catch (IndexOutOfBoundsException | NumberFormatException e) { throw unsupported("parametro numerico mancante"); }
    }
    private static int scaled(int value, double scale, boolean positive) { return Math.max(positive ? 1 : 0, (int) Math.round(value * scale)); }
    private static String join(String[] values) { return String.join(",", values); }
    private static IllegalArgumentException unsupported(String reason) {
        return new IllegalArgumentException("Adattamento non disponibile per questo ZPL (" + reason
                + "). Disattiva Adatta il contenuto per usare il formato precedente.");
    }

    static final class Graphic {
        static final int MAX_BYTES = 4 * 1024 * 1024;
        final byte[] bits; final int width, height, stride;
        Graphic(byte[] bits, int width, int height, int stride) { this.bits = bits; this.width = width; this.height = height; this.stride = stride; }
        static Graphic decode(String params) {
            String[] p = params.trim().split(",", 5);
            if (p.length != 5 || !p[0].equals("A")) throw unsupported("grafica non ASCII");
            int count = number(p, 2), row = number(p, 3);
            if (row < 1 || count < 1 || count > MAX_BYTES || count % row != 0) throw unsupported("dimensioni grafica");
            String data = p[4].replaceAll("\\s+", ""); byte[] pixels;
            if (data.startsWith(":Z64:") || data.startsWith(":B64:")) {
                int tail = data.lastIndexOf(':');
                if (tail <= 5 || data.length() - tail != 5) throw unsupported("grafica Base64 incompleta");
                String encoded = data.substring(5, tail); int given;
                try { given = Integer.parseInt(data.substring(tail + 1), 16); }
                catch (NumberFormatException e) { throw unsupported("CRC grafica"); }
                int crc = 0;
                for (int j = 0; j < encoded.length(); j++) {
                    crc ^= encoded.charAt(j) << 8;
                    for (int k = 0; k < 8; k++) crc = ((crc & 0x8000) != 0 ? crc << 1 ^ 0x1021 : crc << 1) & 0xffff;
                }
                if (given != crc) throw unsupported("CRC grafica non valido");
                byte[] packed;
                try { packed = Base64.getDecoder().decode(encoded); }
                catch (IllegalArgumentException e) { throw unsupported("Base64 grafica"); }
                if (data.startsWith(":B64:")) pixels = packed;
                else {
                    try (InputStream in = new InflaterInputStream(new ByteArrayInputStream(packed)); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                        byte[] buffer = new byte[4096]; int n;
                        while ((n = in.read(buffer)) != -1) { if (out.size() + n > count) throw unsupported("grafica espansa oltre il limite"); out.write(buffer, 0, n); }
                        pixels = out.toByteArray();
                    } catch (IOException e) { throw unsupported("grafica compressa"); }
                }
            } else pixels = decodeHex(data, count, row);
            if (pixels.length != count) throw unsupported("conteggio byte grafica");
            return new Graphic(pixels, row * 8, count / row, row);
        }
        private static byte[] decodeHex(String data, int count, int row) {
            byte[] result = new byte[count]; int at = 0, repeat = 0, rowNibbles = row * 2;
            for (int i = 0; i < data.length(); i++) {
                char c = data.charAt(i);
                if (c >= 'G' && c <= 'Y') { repeat += c - 'G' + 1; continue; }
                if (c >= 'g' && c <= 'z') { repeat += (c - 'g' + 1) * 20; continue; }
                if (c == ':') {
                    if (repeat != 0 || at < rowNibbles || at % rowNibbles != 0 || at + rowNibbles > count * 2) throw unsupported("ripetizione riga grafica");
                    System.arraycopy(result, at / 2 - row, result, at / 2, row); at += rowNibbles; continue;
                }
                int digit = Character.digit(c, 16), n = repeat == 0 ? 1 : repeat;
                if (c == ',' || c == '!') { if (repeat != 0) throw unsupported("riempimento grafica"); digit = c == ',' ? 0 : 15; n = rowNibbles - at % rowNibbles; }
                if (digit < 0 || at + n > count * 2) throw unsupported("dati grafica");
                for (int j = 0; j < n; j++, at++) result[at / 2] |= (byte) (digit << (at % 2 == 0 ? 4 : 0));
                repeat = 0;
            }
            if (at != count * 2 || repeat != 0) throw unsupported("grafica incompleta"); return result;
        }
        Graphic resize(double sx, double sy) {
            int w = Math.max(1, (int) Math.floor(width * sx)), h = Math.max(1, (int) Math.floor(height * sy)), row = (w + 7) / 8;
            if (w == width && h == height) return this;
            byte[] result = new byte[row * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int ox = (int) ((long) x * width / w), oy = (int) ((long) y * height / h);
                if ((bits[oy * stride + ox / 8] & (128 >> (ox % 8))) != 0) result[y * row + x / 8] |= (byte) (128 >> (x % 8));
            }
            return new Graphic(result, w, h, row);
        }
        String zpl() {
            char[] hex = "0123456789ABCDEF".toCharArray(); StringBuilder out = new StringBuilder(bits.length * 2 + 40);
            out.append("^GFA,").append(bits.length).append(',').append(bits.length).append(',').append(stride).append(',');
            for (byte b : bits) out.append(hex[(b & 255) >>> 4]).append(hex[b & 15]); return out.toString();
        }
    }
}
