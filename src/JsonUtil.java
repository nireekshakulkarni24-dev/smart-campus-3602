import java.util.*;

/**
 * Lightweight, zero-dependency JSON parser and serializer for Smart Campus 360.
 * Handles JSON objects, arrays, strings (with standard escapes), numbers, booleans, and null.
 */
public final class JsonUtil {
    private JsonUtil() {}

    public static Map<String, Object> parseObject(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        Parser p = new Parser(json);
        p.skipWs();
        if (p.peek() != '{') return new LinkedHashMap<>();
        return p.readObject();
    }

    public static List<Object> parseArray(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        Parser p = new Parser(json);
        p.skipWs();
        if (p.peek() != '[') return new ArrayList<>();
        return p.readArray();
    }

    public static String val(String json, String key) {
        if (json == null || json.isBlank() || key == null) return "";
        Map<String, Object> map = parseObject(json);
        Object v = map.get(key);
        if (v == null) return "";
        return String.valueOf(v);
    }

    public static String toJson(Object value) {
        if (value == null) return "null";
        if (value instanceof Boolean || value instanceof Number) return value.toString();
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (var e : map.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append('"').append(escape(String.valueOf(e.getKey()))).append("\":").append(toJson(e.getValue()));
            }
            return sb.append('}').toString();
        }
        if (value instanceof Collection<?> col) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object item : col) {
                if (!first) sb.append(',');
                first = false;
                sb.append(toJson(item));
            }
            return sb.append(']').toString();
        }
        return '"' + escape(String.valueOf(value)) + '"';
    }

    public static String escape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    private static final class Parser {
        private final String s;
        private int i;

        Parser(String s) { this.s = s; }

        void skipWs() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        }

        char peek() {
            return i < s.length() ? s.charAt(i) : '\0';
        }

        Object readValue() {
            skipWs();
            if (i >= s.length()) return null;
            char c = s.charAt(i);
            if (c == '{') return readObject();
            if (c == '[') return readArray();
            if (c == '"') return readString();
            if (c == 't' && s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
            if (c == 'f' && s.startsWith("false", i)) { i += 5; return Boolean.FALSE; }
            if (c == 'n' && s.startsWith("null", i)) { i += 4; return null; }
            return readNumber();
        }

        Map<String, Object> readObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            i++; // {
            skipWs();
            if (peek() == '}') { i++; return map; }
            while (i < s.length()) {
                skipWs();
                if (peek() != '"') break;
                String key = readString();
                skipWs();
                if (peek() != ':') break;
                i++;
                Object val = readValue();
                map.put(key, val);
                skipWs();
                if (peek() == ',') { i++; continue; }
                if (peek() == '}') { i++; break; }
                break;
            }
            return map;
        }

        List<Object> readArray() {
            List<Object> list = new ArrayList<>();
            i++; // [
            skipWs();
            if (peek() == ']') { i++; return list; }
            while (i < s.length()) {
                Object val = readValue();
                list.add(val);
                skipWs();
                if (peek() == ',') { i++; continue; }
                if (peek() == ']') { i++; break; }
                break;
            }
            return list;
        }

        String readString() {
            StringBuilder sb = new StringBuilder();
            i++; // "
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') return sb.toString();
                if (c == '\\' && i < s.length()) {
                    char e = s.charAt(i++);
                    switch (e) {
                        case '"', '\\', '/' -> sb.append(e);
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'u' -> {
                            if (i + 4 <= s.length()) {
                                try {
                                    sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                                    i += 4;
                                } catch (NumberFormatException ignored) {}
                            }
                        }
                        default -> sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        String readNumber() {
            int start = i;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (Character.isDigit(c) || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') i++;
                else break;
            }
            return s.substring(start, i);
        }
    }
}
