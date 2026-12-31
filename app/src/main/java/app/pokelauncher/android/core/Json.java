package app.pokelauncher.android.core;

import java.util.*;

/** JSON mínimo para el manifest.json de las copias. */
final class Json {
    private final String s;
    private int i;

    private Json(String s) { this.s = s; }

    static Object parse(String text) {
        Json j = new Json(text);
        Object value = j.value(0);
        j.space();
        if (j.i != text.length()) throw new IllegalArgumentException("JSON");
        return value;
    }

    private void space() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    private boolean eat(char c) {
        space();
        if (i < s.length() && s.charAt(i) == c) { i++; return true; }
        return false;
    }

    private void expect(char c) {
        if (!eat(c)) throw new IllegalArgumentException("JSON");
    }

    private Object value(int depth) {
        if (depth > 16) throw new IllegalArgumentException("JSON");
        if (eat('{')) {
            Map<String, Object> map = new LinkedHashMap<>();
            if (eat('}')) return map;
            do {
                expect('"');
                String key = string();
                expect(':');
                map.put(key, value(depth + 1));
            } while (eat(','));
            expect('}');
            return map;
        }
        if (eat('[')) {
            List<Object> list = new ArrayList<>();
            if (eat(']')) return list;
            do list.add(value(depth + 1)); while (eat(','));
            expect(']');
            return list;
        }
        if (eat('"')) return string();
        int start = i;
        while (i < s.length() && ",}] \t\r\n".indexOf(s.charAt(i)) < 0) i++;
        String word = s.substring(start, i);
        if (word.equals("true")) return Boolean.TRUE;
        if (word.equals("false")) return Boolean.FALSE;
        if (word.equals("null")) return null;
        return Double.valueOf(word);
    }

    private String string() {
        StringBuilder out = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') return out.toString();
            if (c != '\\') { out.append(c); continue; }
            if (i >= s.length()) break;
            char e = s.charAt(i++);
            if (e == 'n') out.append('\n');
            else if (e == 't') out.append('\t');
            else if (e == 'r') out.append('\r');
            else if (e == 'b') out.append('\b');
            else if (e == 'f') out.append('\f');
            else if (e == 'u' && i + 4 <= s.length()) {
                out.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                i += 4;
            } else out.append(e);
        }
        throw new IllegalArgumentException("JSON");
    }

    static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < 32) out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }
}
