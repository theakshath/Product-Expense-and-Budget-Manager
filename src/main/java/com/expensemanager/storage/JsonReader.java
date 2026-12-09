package com.expensemanager.storage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure Core Java recursive-descent JSON parser.
 * Parses JSON text into Map&lt;String, Object&gt;, List&lt;Object&gt;, String, Number, Boolean, or null.
 */
public class JsonReader {
    private final String input;
    private int pos;

    public JsonReader(String input) {
        this.input = input == null ? "" : input;
        this.pos = 0;
    }

    public static Object parse(String json) throws JsonParseException {
        if (json == null || json.trim().isEmpty()) {
            throw new JsonParseException("JSON input is empty.");
        }
        JsonReader reader = new JsonReader(json);
        Object value = reader.parseValue();
        reader.skipWhitespace();
        if (reader.pos < reader.input.length()) {
            throw new JsonParseException("Unexpected trailing character at position " + reader.pos);
        }
        return value;
    }

    private Object parseValue() throws JsonParseException {
        skipWhitespace();
        if (pos >= input.length()) {
            throw new JsonParseException("Unexpected end of JSON input.");
        }
        char ch = input.charAt(pos);
        switch (ch) {
            case '{':
                return parseObject();
            case '[':
                return parseArray();
            case '"':
                return parseString();
            case 't':
            case 'f':
                return parseBoolean();
            case 'n':
                return parseNull();
            default:
                if (ch == '-' || (ch >= '0' && ch <= '9')) {
                    return parseNumber();
                }
                throw new JsonParseException("Unexpected character '" + ch + "' at position " + pos);
        }
    }

    private Map<String, Object> parseObject() throws JsonParseException {
        Map<String, Object> map = new LinkedHashMap<>();
        expect('{');
        skipWhitespace();
        if (peek('}')) {
            pos++;
            return map;
        }
        while (true) {
            skipWhitespace();
            if (!peek('"')) {
                throw new JsonParseException("Expected string key at position " + pos);
            }
            String key = parseString();
            skipWhitespace();
            expect(':');
            Object value = parseValue();
            map.put(key, value);
            skipWhitespace();
            if (peek(',')) {
                pos++;
            } else if (peek('}')) {
                pos++;
                break;
            } else {
                throw new JsonParseException("Expected ',' or '}' at position " + pos);
            }
        }
        return map;
    }

    private List<Object> parseArray() throws JsonParseException {
        List<Object> list = new ArrayList<>();
        expect('[');
        skipWhitespace();
        if (peek(']')) {
            pos++;
            return list;
        }
        while (true) {
            Object value = parseValue();
            list.add(value);
            skipWhitespace();
            if (peek(',')) {
                pos++;
            } else if (peek(']')) {
                pos++;
                break;
            } else {
                throw new JsonParseException("Expected ',' or ']' at position " + pos);
            }
        }
        return list;
    }

    private String parseString() throws JsonParseException {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (pos < input.length()) {
            char ch = input.charAt(pos++);
            if (ch == '"') {
                return sb.toString();
            }
            if (ch == '\\') {
                if (pos >= input.length()) {
                    throw new JsonParseException("Unterminated escape sequence in string.");
                }
                char esc = input.charAt(pos++);
                switch (esc) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 > input.length()) {
                            throw new JsonParseException("Invalid unicode escape at position " + pos);
                        }
                        String hex = input.substring(pos, pos + 4);
                        try {
                            sb.append((char) Integer.parseInt(hex, 16));
                        } catch (NumberFormatException e) {
                            throw new JsonParseException("Invalid unicode hex: " + hex, e);
                        }
                        pos += 4;
                        break;
                    default:
                        throw new JsonParseException("Invalid escape character '\\" + esc + "'");
                }
            } else {
                sb.append(ch);
            }
        }
        throw new JsonParseException("Unterminated string literal.");
    }

    private Number parseNumber() throws JsonParseException {
        int start = pos;
        if (peek('-')) {
            pos++;
        }
        if (pos >= input.length() || !Character.isDigit(input.charAt(pos))) {
            throw new JsonParseException("Invalid number at position " + start);
        }
        while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
            pos++;
        }
        boolean isFloat = false;
        if (pos < input.length() && input.charAt(pos) == '.') {
            isFloat = true;
            pos++;
            if (pos >= input.length() || !Character.isDigit(input.charAt(pos))) {
                throw new JsonParseException("Invalid decimal number at position " + start);
            }
            while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
                pos++;
            }
        }
        if (pos < input.length() && (input.charAt(pos) == 'e' || input.charAt(pos) == 'E')) {
            isFloat = true;
            pos++;
            if (pos < input.length() && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) {
                pos++;
            }
            if (pos >= input.length() || !Character.isDigit(input.charAt(pos))) {
                throw new JsonParseException("Invalid exponent in number at position " + start);
            }
            while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
                pos++;
            }
        }
        String raw = input.substring(start, pos);
        try {
            if (isFloat) {
                return Double.parseDouble(raw);
            }
            long val = Long.parseLong(raw);
            if (val >= Integer.MIN_VALUE && val <= Integer.MAX_VALUE) {
                return (int) val;
            }
            return val;
        } catch (NumberFormatException e) {
            throw new JsonParseException("Number out of range: " + raw, e);
        }
    }

    private Boolean parseBoolean() throws JsonParseException {
        if (input.startsWith("true", pos)) {
            pos += 4;
            return Boolean.TRUE;
        }
        if (input.startsWith("false", pos)) {
            pos += 5;
            return Boolean.FALSE;
        }
        throw new JsonParseException("Invalid boolean at position " + pos);
    }

    private Object parseNull() throws JsonParseException {
        if (input.startsWith("null", pos)) {
            pos += 4;
            return null;
        }
        throw new JsonParseException("Invalid null literal at position " + pos);
    }

    private void skipWhitespace() {
        while (pos < input.length()) {
            char ch = input.charAt(pos);
            if (ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r') {
                pos++;
            } else {
                break;
            }
        }
    }

    private boolean peek(char expected) {
        return pos < input.length() && input.charAt(pos) == expected;
    }

    private void expect(char expected) throws JsonParseException {
        if (pos >= input.length() || input.charAt(pos) != expected) {
            throw new JsonParseException("Expected '" + expected + "' at position " + pos);
        }
        pos++;
    }
}
