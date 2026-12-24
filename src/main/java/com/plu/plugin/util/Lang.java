package com.plu.plugin.util;

import com.plu.plugin.Main;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 多语言支持：读取 config.yml 的 language（zh / en），
 * 使用内置词典对游戏内消息、GUI 文本、Web 前端资源与 /pay 页面做英文翻译。
 */
public final class Lang {

    private static volatile boolean english = false;
    private static volatile Dictionary dict = Dictionary.EMPTY;

    private Lang() {}

    /** 启动 / 重载时调用，读取语言配置并加载词典。 */
    public static void load(Main plugin) {
        String code = plugin == null ? "zh" : plugin.getConfig().getString("language", "zh");
        english = isEnglishCode(code);
        dict = Dictionary.load(plugin);
    }

    public static boolean isEnglish() {
        return english;
    }

    /** 根据配置文案返回中文或英文，用于无法用词典拼接的句子。 */
    public static String pick(String zh, String en) {
        return english ? en : zh;
    }

    private static boolean isEnglishCode(String code) {
        if (code == null) return false;
        String c = code.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        return c.equals("en") || c.equals("english") || c.startsWith("en_");
    }

    /**
     * 翻译带 & / § 颜色代码的游戏内文本：匹配时忽略颜色代码，输出保留匹配起点前的颜色代码。
     */
    public static String translate(String text) {
        Dictionary d = dict;
        if (!english || text == null || text.isEmpty() || !containsCjk(text)) return text;
        return d.translateColored(text);
    }

    /** 翻译不含颜色代码语义的纯文本（Web 页面、JS 字符串、HTML 等）。 */
    public static String translatePlain(String text) {
        Dictionary d = dict;
        if (!english || text == null || text.isEmpty() || !containsCjk(text)) return text;
        return d.translatePlainInternal(text);
    }

    /** 翻译 JS 源码中的字符串字面量（保留代码结构与转义）。 */
    public static String translateJs(String source) {
        Dictionary d = dict;
        if (!english || source == null || source.isEmpty() || !containsCjk(source)) return source;
        return d.translateJs(source);
    }

    static boolean containsCjk(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x4e00 && c <= 0x9fff) return true;
        }
        return false;
    }

    private static boolean isCjk(char c) {
        return c >= 0x4e00 && c <= 0x9fff;
    }

    private static boolean isColorCode(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F')
                || (c >= 'k' && c <= 'o') || (c >= 'K' && c <= 'O') || c == 'r' || c == 'R';
    }

    private static String unescape(String s) {
        if (s.indexOf('\\') < 0) return s;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length()) {
                sb.append(c);
                continue;
            }
            char n = s.charAt(++i);
            switch (n) {
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case 'r' -> sb.append('\r');
                case '\\' -> sb.append('\\');
                default -> sb.append(n);
            }
        }
        return sb.toString();
    }

    private static final class Node {
        final Map<Character, Node> next = new HashMap<>();
        String target;
    }

    private static final class Dictionary {
        static final Dictionary EMPTY = new Dictionary();

        final Map<String, String> exact = new HashMap<>();
        final Map<String, String> single = new HashMap<>();
        final Node root = new Node();

        static Dictionary load(Main plugin) {
            Dictionary d = new Dictionary();
            try (InputStream in = Lang.class.getResourceAsStream("/lang/en_us.txt")) {
                if (in == null) {
                    if (plugin != null) plugin.getLogger().warning("Language file lang/en_us.txt not found in jar.");
                    return d;
                }
                try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (line.isEmpty() || line.startsWith("#")) continue;
                        int tab = line.indexOf('\t');
                        if (tab <= 0) continue;
                        String src = unescape(line.substring(0, tab));
                        String dst = unescape(line.substring(tab + 1));
                        if (src.isEmpty() || dst.isEmpty()) continue;
                        d.put(src, dst);
                    }
                }
            } catch (IOException e) {
                if (plugin != null) plugin.getLogger().warning("Failed to load language file: " + e.getMessage());
            }
            return d;
        }

        void put(String src, String dst) {
            exact.put(src, dst);
            if (src.length() == 1) {
                single.put(src, dst);
                return;
            }
            Node node = root;
            for (int i = 0; i < src.length(); i++) {
                node = node.next.computeIfAbsent(src.charAt(i), k -> new Node());
            }
            node.target = dst;
        }

        String translateColored(String input) {
            int n = input.length();
            StringBuilder plain = new StringBuilder(n);
            int[] startMap = new int[n];
            int[] endMap = new int[n];
            int plen = 0;
            for (int i = 0; i < n; ) {
                char c = input.charAt(i);
                if ((c == '&' || c == '§') && i + 1 < n && isColorCode(input.charAt(i + 1))) {
                    i += 2;
                    continue;
                }
                startMap[plen] = i;
                endMap[plen] = i + 1;
                plain.append(c);
                plen++;
                i++;
            }
            if (plen == 0) return input;
            String plainStr = plain.toString();
            String exactHit = exact.get(plainStr);
            if (exactHit != null) {
                return input.substring(0, startMap[0]) + exactHit;
            }
            StringBuilder out = new StringBuilder(input.length() + 16);
            int cursor = 0;
            int p = 0;
            while (p < plen) {
                int bestEnd = -1;
                String best = null;
                Node node = root;
                for (int q = p; q < plen; q++) {
                    node = node.next.get(plainStr.charAt(q));
                    if (node == null) break;
                    if (node.target != null) {
                        best = node.target;
                        bestEnd = q + 1;
                    }
                }
                if (best == null) {
                    char pc = plainStr.charAt(p);
                    String one = single.get(String.valueOf(pc));
                    if (one != null) {
                        char prev = p > 0 ? plainStr.charAt(p - 1) : 0;
                        char next = p + 1 < plen ? plainStr.charAt(p + 1) : 0;
                        if ((prev == 0 || !isCjk(prev)) && (next == 0 || !isCjk(next))) {
                            best = one;
                            bestEnd = p + 1;
                        }
                    }
                }
                if (best != null) {
                    out.append(input, cursor, startMap[p]);
                    out.append(best);
                    cursor = endMap[bestEnd - 1];
                    p = bestEnd;
                } else {
                    p++;
                }
            }
            out.append(input, cursor, n);
            return out.toString();
        }

        String translatePlainInternal(String input) {
            String exactHit = exact.get(input);
            if (exactHit != null) return exactHit;
            int n = input.length();
            StringBuilder out = new StringBuilder(n + 16);
            int cursor = 0;
            int p = 0;
            while (p < n) {
                int bestEnd = -1;
                String best = null;
                Node node = root;
                for (int q = p; q < n; q++) {
                    node = node.next.get(input.charAt(q));
                    if (node == null) break;
                    if (node.target != null) {
                        best = node.target;
                        bestEnd = q + 1;
                    }
                }
                if (best == null) {
                    String one = single.get(String.valueOf(input.charAt(p)));
                    if (one != null) {
                        char prev = p > 0 ? input.charAt(p - 1) : 0;
                        char next = p + 1 < n ? input.charAt(p + 1) : 0;
                        if ((prev == 0 || !isCjk(prev)) && (next == 0 || !isCjk(next))) {
                            best = one;
                            bestEnd = p + 1;
                        }
                    }
                }
                if (best != null) {
                    out.append(input, cursor, p);
                    out.append(best);
                    cursor = bestEnd;
                    p = bestEnd;
                } else {
                    p++;
                }
            }
            out.append(input, cursor, n);
            return out.toString();
        }

        // ---------------- JS 字符串字面量翻译 ----------------

        String translateJs(String src) {
            StringBuilder out = new StringBuilder(src.length() + 256);
            int n = src.length();
            int i = 0;
            char prevSig = 0;
            String prevWord = "";
            while (i < n) {
                char c = src.charAt(i);
                if (c == '/' && i + 1 < n && src.charAt(i + 1) == '/') {
                    int start = i;
                    while (i < n && src.charAt(i) != '\n') i++;
                    out.append(src, start, i);
                    continue;
                }
                if (c == '/' && i + 1 < n && src.charAt(i + 1) == '*') {
                    int start = i;
                    i += 2;
                    while (i + 1 < n && !(src.charAt(i) == '*' && src.charAt(i + 1) == '/')) i++;
                    i = Math.min(n, i + 2);
                    out.append(src, start, i);
                    continue;
                }
                if (c == '"' || c == '\'' || c == '`') {
                    int start = i;
                    char quote = c;
                    i++;
                    StringBuilder raw = new StringBuilder();
                    while (i < n) {
                        char ch = src.charAt(i);
                        if (ch == '\\') {
                            raw.append(ch);
                            if (i + 1 < n) raw.append(src.charAt(i + 1));
                            i += 2;
                            continue;
                        }
                        if (ch == quote) break;
                        if (quote != '`' && (ch == '\n' || ch == '\r')) break;
                        raw.append(ch);
                        i++;
                    }
                    int contentEnd = i;
                    if (i < n && src.charAt(i) == quote) i++;
                    String decoded = decodeJs(raw.toString());
                    if (containsCjk(decoded)) {
                        String translated = translatePlainInternal(decoded);
                        if (!translated.equals(decoded)) {
                            out.append(quote).append(encodeJs(translated, quote)).append(quote);
                        } else {
                            out.append(src, start, i);
                        }
                    } else {
                        out.append(src, start, i);
                    }
                    prevSig = quote;
                    prevWord = "";
                    continue;
                }
                if (c == '/' && (isRegexPrev(prevSig) || isRegexKeyword(prevWord))) {
                    int start = i;
                    i++;
                    boolean inClass = false;
                    while (i < n) {
                        char ch = src.charAt(i++);
                        if (ch == '\\') {
                            if (i < n) i++;
                            continue;
                        }
                        if (ch == '[') inClass = true;
                        else if (ch == ']') inClass = false;
                        else if (ch == '/' && !inClass) break;
                        else if (ch == '\n') break;
                    }
                    out.append(src, start, i);
                    prevSig = 'r';
                    prevWord = "";
                    continue;
                }
                if (Character.isJavaIdentifierStart(c)) {
                    int start = i;
                    i++;
                    while (i < n && Character.isJavaIdentifierPart(src.charAt(i))) i++;
                    String word = src.substring(start, i);
                    out.append(src, start, i);
                    prevWord = word;
                    prevSig = src.charAt(i - 1);
                    continue;
                }
                if (!Character.isWhitespace(c)) {
                    prevSig = c;
                    prevWord = "";
                }
                out.append(c);
                i++;
            }
            return out.toString();
        }

        private static boolean isRegexPrev(char c) {
            return c == 0 || c == '(' || c == ',' || c == '=' || c == ':' || c == '['
                    || c == '!' || c == '&' || c == '|' || c == '?' || c == '{' || c == '}'
                    || c == ';' || c == '+' || c == '-' || c == '*' || c == '%' || c == '~'
                    || c == '^' || c == '<' || c == '>' || c == '"' || c == '\'' || c == '`';
        }

        private static boolean isRegexKeyword(String word) {
            return switch (word) {
                case "return", "typeof", "instanceof", "in", "of", "new", "delete", "void",
                        "throw", "case", "do", "else", "yield", "await" -> true;
                default -> false;
            };
        }

        private static String decodeJs(String s) {
            if (s.indexOf('\\') < 0) return s;
            StringBuilder sb = new StringBuilder(s.length());
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c != '\\' || i + 1 >= s.length()) {
                    sb.append(c);
                    continue;
                }
                char n = s.charAt(++i);
                switch (n) {
                    case 'n' -> sb.append('\n');
                    case 't' -> sb.append('\t');
                    case 'r' -> sb.append('\r');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'v' -> sb.append('\u000B');
                    case '0' -> sb.append('\0');
                    case '"' -> sb.append('"');
                    case '\'' -> sb.append('\'');
                    case '`' -> sb.append('`');
                    case '\\' -> sb.append('\\');
                    case '\n' -> { /* line continuation */ }
                    case 'x' -> {
                        if (i + 2 < s.length()) {
                            try {
                                sb.append((char) Integer.parseInt(s.substring(i + 1, i + 3), 16));
                                i += 2;
                            } catch (NumberFormatException e) {
                                sb.append('x');
                            }
                        } else {
                            sb.append('x');
                        }
                    }
                    case 'u' -> {
                        if (i + 1 < s.length() && s.charAt(i + 1) == '{') {
                            int end = s.indexOf('}', i + 2);
                            if (end > 0) {
                                try {
                                    sb.appendCodePoint(Integer.parseInt(s.substring(i + 2, end), 16));
                                    i = end;
                                } catch (NumberFormatException e) {
                                    sb.append('u');
                                }
                            } else {
                                sb.append('u');
                            }
                        } else if (i + 4 < s.length()) {
                            try {
                                sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                                i += 4;
                            } catch (NumberFormatException e) {
                                sb.append('u');
                            }
                        } else {
                            sb.append('u');
                        }
                    }
                    default -> sb.append(n);
                }
            }
            return sb.toString();
        }

        private static String encodeJs(String s, char quote) {
            StringBuilder sb = new StringBuilder(s.length() + 16);
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    case '\b' -> sb.append("\\b");
                    case '\f' -> sb.append("\\f");
                    default -> {
                        if (c == quote) {
                            sb.append('\\').append(c);
                        } else if (c < 0x20) {
                            sb.append(String.format("\\u%04x", (int) c));
                        } else {
                            sb.append(c);
                        }
                    }
                }
            }
            return sb.toString();
        }
    }
}
