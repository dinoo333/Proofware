package io.proofware.trace;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The small part of JSON a trace line uses: objects, arrays, strings and whole numbers. */
final class Json {
  /**
   * The deepest nesting of objects and arrays a line may have. A trace line is one object of
   * strings, numbers and one array of strings, so it nests twice; the limit leaves room for more
   * and stops a line that would exhaust the stack of the reader.
   */
  static final int DEFAULT_DEPTH = 8;

  private final String text;
  private final int limit;
  private int depth;
  private int position;

  private Json(String text, int limit) {
    this.text = text;
    this.limit = limit;
  }

  static String quote(String value) {
    StringBuilder out = new StringBuilder("\"");
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      if (c == '"' || c == '\\') {
        out.append('\\').append(c);
      } else if (c < 0x20) {
        out.append(String.format("\\u%04x", (int) c));
      } else {
        out.append(c);
      }
    }
    return out.append('"').toString();
  }

  static String array(List<String> values) {
    StringBuilder out = new StringBuilder("[");
    for (int i = 0; i < values.size(); i++) {
      out.append(i == 0 ? "" : ",").append(quote(values.get(i)));
    }
    return out.append(']').toString();
  }

  /**
   * Reads one object. A string value is a String, a number a Long, an array a List.
   *
   * @throws IllegalArgumentException when the text is not one object, or nests objects and arrays
   *     deeper than {@link #DEFAULT_DEPTH} levels
   */
  static Map<String, Object> object(String text) {
    return object(text, DEFAULT_DEPTH);
  }

  /**
   * Reads one object as {@link #object(String)} does, with {@code limit} levels of nesting. The
   * object itself is level 1; a string or a number is no level.
   *
   * @throws IllegalArgumentException when {@code limit} is below 1, or as there
   */
  @SuppressWarnings("unchecked")
  static Map<String, Object> object(String text, int limit) {
    if (limit < 1) {
      throw new IllegalArgumentException("the nesting limit is below 1");
    }
    Json json = new Json(text, limit);
    Object value = json.value();
    json.skipSpace();
    if (json.position != text.length() || !(value instanceof Map)) {
      throw new IllegalArgumentException("the line is not one JSON object");
    }
    return (Map<String, Object>) value;
  }

  private Object value() {
    skipSpace();
    char c = peek();
    if (c == '{') {
      enter();
      Map<String, Object> out = objectValue();
      depth--;
      return out;
    }
    if (c == '[') {
      enter();
      List<Object> out = arrayValue();
      depth--;
      return out;
    }
    if (c == '"') {
      return stringValue();
    }
    if (c == '-' || isDigit(c)) {
      return numberValue();
    }
    throw new IllegalArgumentException("unexpected '" + c + "' at column " + (position + 1));
  }

  /** Opens one level, or rejects the line when that level is deeper than the limit. */
  private void enter() {
    if (depth == limit) {
      throw new IllegalArgumentException("nesting is deeper than " + limit + " levels at column "
          + (position + 1));
    }
    depth++;
  }

  private Map<String, Object> objectValue() {
    Map<String, Object> out = new LinkedHashMap<>();
    position++;
    skipSpace();
    if (peek() == '}') {
      position++;
      return out;
    }
    while (true) {
      skipSpace();
      String key = stringValue();
      skipSpace();
      expect(':');
      out.put(key, value());
      skipSpace();
      if (peek() == ',') {
        position++;
      } else {
        expect('}');
        return out;
      }
    }
  }

  private List<Object> arrayValue() {
    List<Object> out = new ArrayList<>();
    position++;
    skipSpace();
    if (peek() == ']') {
      position++;
      return out;
    }
    while (true) {
      out.add(value());
      skipSpace();
      if (peek() == ',') {
        position++;
      } else {
        expect(']');
        return out;
      }
    }
  }

  private String stringValue() {
    expect('"');
    StringBuilder out = new StringBuilder();
    while (true) {
      char c = peek();
      position++;
      if (c == '"') {
        return out.toString();
      }
      if (c != '\\') {
        out.append(c);
        continue;
      }
      char escaped = peek();
      position++;
      switch (escaped) {
        case 'n' -> out.append('\n');
        case 't' -> out.append('\t');
        case 'r' -> out.append('\r');
        case 'b' -> out.append('\b');
        case 'f' -> out.append('\f');
        case 'u' -> {
          if (position + 4 > text.length()) {
            throw new IllegalArgumentException("unfinished escape at column " + position);
          }
          out.append((char) Integer.parseInt(text.substring(position, position + 4), 16));
          position += 4;
        }
        default -> out.append(escaped);
      }
    }
  }

  private Long numberValue() {
    int start = position;
    position++;
    while (position < text.length() && isDigit(text.charAt(position))) {
      position++;
    }
    return Long.valueOf(text.substring(start, position));
  }

  private void expect(char wanted) {
    if (peek() != wanted) {
      throw new IllegalArgumentException("expected '" + wanted + "' at column " + (position + 1));
    }
    position++;
  }

  private char peek() {
    if (position >= text.length()) {
      throw new IllegalArgumentException("the line ends too early");
    }
    return text.charAt(position);
  }

  private void skipSpace() {
    while (position < text.length() && Character.isWhitespace(text.charAt(position))) {
      position++;
    }
  }

  private static boolean isDigit(char c) {
    return c >= '0' && c <= '9';
  }
}
