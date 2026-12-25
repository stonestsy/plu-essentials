package com.plu.plugin.storage;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 解析插件内部使用的 SQL 子集（SELECT / INSERT / INSERT IGNORE / 	UPDATE / DELETE 及 MySQL 风格 UPSERT），
 * 既用于把 SQL 重写为各 SQL 方言，也用于把同样的操作映射到 MongoDB / Redis 行存储。
 */
final class SqlParser {

    enum Kind { SELECT, INSERT, UPDATE, DELETE }

    static final class Parsed {
        Kind kind;
        StorageSchema.Table table;
        final List<String> columns = new ArrayList<>();
        final Map<String, Object> row = new LinkedHashMap<>();
        final Map<String, Object> set = new LinkedHashMap<>();
        final Map<String, Object> where = new LinkedHashMap<>();
        final Map<String, String> onDuplicate = new LinkedHashMap<>();
        boolean ignore;
        String orderBy;
        boolean desc;
        Integer limit;
        Object[] boundParams = new Object[0];
    }

    private static final Pattern LIMIT_RE = Pattern.compile("(?is)^(.*)\\s+LIMIT\\s+(\\d+)$");
    private static final Pattern WHERE_COND = Pattern.compile("^([A-Za-z0-9_]+)\\s*=\\s*\\?$");
    private static final Pattern ASSIGN = Pattern.compile("^([A-Za-z0-9_]+)\\s*=\\s*\\?$");
    private static final Pattern ON_DUP = Pattern.compile(
            "^([A-Za-z0-9_]+)\\s*=\\s*VALUES\\(\\s*([A-Za-z0-9_]+)\\s*\\)$", Pattern.CASE_INSENSITIVE);

    private SqlParser() {}

    static String normalize(String sql) {
        return sql == null ? "" : sql.trim().replaceAll("\\s+", " ");
    }

    static boolean isLastInsertIdQuery(String sql) {
        return normalize(sql).equalsIgnoreCase("SELECT LAST_INSERT_ID()");
    }

    static Parsed parse(String sql, Object[] params, StorageSchema schema) throws SQLException {
        String s = normalize(sql);
        Object[] args = params == null ? new Object[0] : params;
        Cursor cursor = new Cursor(args);
        Parsed p;
        if (startsWith(s, "SELECT ")) {
            p = parseSelect(s, schema, cursor);
        } else if (startsWith(s, "INSERT ")) {
            p = parseInsert(s, schema, cursor);
        } else if (startsWith(s, "UPDATE ")) {
            p = parseUpdate(s, schema, cursor);
        } else if (startsWith(s, "DELETE ")) {
            p = parseDelete(s, schema, cursor);
        } else {
            throw new SQLException("Unsupported SQL statement: " + s);
        }
        if (cursor.pos != args.length) {
            throw new SQLException("SQL parameter count mismatch (" + args.length + " given, " + cursor.pos + " used): " + s);
        }
        return p;
    }

    private static Parsed parseSelect(String s, StorageSchema schema, Cursor cursor) throws SQLException {
        Parsed p = new Parsed();
        p.kind = Kind.SELECT;
        String body = s.substring(7).trim();
        int fromIdx = indexOfKeyword(body, " FROM ");
        if (fromIdx < 0) throw new SQLException("Invalid SELECT: " + s);
        String colsPart = body.substring(0, fromIdx).trim();
        String rest = body.substring(fromIdx + 6).trim();

        Matcher lm = LIMIT_RE.matcher(rest);
        if (lm.matches()) {
            rest = lm.group(1).trim();
            p.limit = Integer.parseInt(lm.group(2));
        }
        int orderIdx = indexOfKeyword(rest, " ORDER BY ");
        if (orderIdx >= 0) {
            String orderPart = rest.substring(orderIdx + 10).trim();
            rest = rest.substring(0, orderIdx).trim();
            String[] tokens = orderPart.split("\\s+");
            if (tokens.length > 2) throw new SQLException("Invalid ORDER BY: " + orderPart);
            p.orderBy = tokens[0].toLowerCase(Locale.ROOT);
            if (tokens.length == 2) {
                if (tokens[1].equalsIgnoreCase("DESC")) p.desc = true;
                else if (!tokens[1].equalsIgnoreCase("ASC")) throw new SQLException("Invalid ORDER BY: " + orderPart);
            }
        }
        String tableName;
        String wherePart = null;
        int whereIdx = indexOfKeyword(rest, " WHERE ");
        if (whereIdx >= 0) {
            tableName = rest.substring(0, whereIdx).trim();
            wherePart = rest.substring(whereIdx + 7).trim();
        } else {
            tableName = rest.trim();
        }
        p.table = requireTable(schema, tableName, s);

        if (colsPart.equals("*")) {
            for (StorageSchema.Column c : p.table.columns) p.columns.add(c.name);
        } else {
            for (String raw : colsPart.split(",")) {
                String col = raw.trim().toLowerCase(Locale.ROOT);
                requireColumn(p.table, col, s);
                p.columns.add(col);
            }
        }
        if (p.orderBy != null) requireColumn(p.table, p.orderBy, s);
        parseWhere(wherePart, p, cursor, s);
        p.boundParams = cursor.bound.toArray();
        return p;
    }

    private static Parsed parseInsert(String s, StorageSchema schema, Cursor cursor) throws SQLException {
        Parsed p = new Parsed();
        p.kind = Kind.INSERT;
        String rest;
        if (startsWith(s, "INSERT IGNORE INTO ")) {
            p.ignore = true;
            rest = s.substring("INSERT IGNORE INTO ".length()).trim();
        } else if (startsWith(s, "INSERT INTO ")) {
            rest = s.substring("INSERT INTO ".length()).trim();
        } else {
            throw new SQLException("Unsupported INSERT: " + s);
        }
        int lp = rest.indexOf('(');
        if (lp < 0) throw new SQLException("Invalid INSERT: " + s);
        String tableName = rest.substring(0, lp).trim();
        int rp = rest.indexOf(')', lp);
        if (rp < 0) throw new SQLException("Invalid INSERT: " + s);
        String colsPart = rest.substring(lp + 1, rp).trim();
        String after = rest.substring(rp + 1).trim();
        if (!startsWith(after, "VALUES")) throw new SQLException("Invalid INSERT (missing VALUES): " + s);
        int vp = after.indexOf('(');
        if (vp < 0) throw new SQLException("Invalid INSERT: " + s);
        int vpe = after.indexOf(')', vp);
        if (vpe < 0) throw new SQLException("Invalid INSERT: " + s);
        String vals = after.substring(vp + 1, vpe).trim();
        String onDupPart = after.substring(vpe + 1).trim();

        p.table = requireTable(schema, tableName, s);
        for (String raw : colsPart.split(",")) {
            String col = raw.trim().toLowerCase(Locale.ROOT);
            requireColumn(p.table, col, s);
            p.columns.add(col);
        }
        String[] placeholders = vals.isEmpty() ? new String[0] : vals.split(",");
        if (placeholders.length != p.columns.size()) {
            throw new SQLException("INSERT column/value count mismatch: " + s);
        }
        for (String ph : placeholders) {
            if (!ph.trim().equals("?")) throw new SQLException("Only ? placeholders are supported: " + s);
        }
        for (String col : p.columns) {
            Object raw = cursor.next();
            p.row.put(col, raw);
            cursor.bound.add(p.table.convertForSqlBind(col, raw));
        }
        if (!onDupPart.isEmpty()) {
            if (!startsWith(onDupPart, "ON DUPLICATE KEY UPDATE ")) {
                throw new SQLException("Unsupported INSERT suffix: " + onDupPart);
            }
            String sets = onDupPart.substring("ON DUPLICATE KEY UPDATE ".length()).trim();
            for (String part : sets.split(",")) {
                Matcher m = ON_DUP.matcher(part.trim());
                if (!m.matches()) throw new SQLException("Unsupported ON DUPLICATE assignment: " + part);
                String target = m.group(1).toLowerCase(Locale.ROOT);
                String source = m.group(2).toLowerCase(Locale.ROOT);
                requireColumn(p.table, target, s);
                requireColumn(p.table, source, s);
                p.onDuplicate.put(target, source);
            }
        }
        p.boundParams = cursor.bound.toArray();
        return p;
    }

    private static Parsed parseUpdate(String s, StorageSchema schema, Cursor cursor) throws SQLException {
        Parsed p = new Parsed();
        p.kind = Kind.UPDATE;
        String rest = s.substring(7).trim();
        int setIdx = indexOfKeyword(rest, " SET ");
        if (setIdx < 0) throw new SQLException("Invalid UPDATE: " + s);
        String tableName = rest.substring(0, setIdx).trim();
        String afterSet = rest.substring(setIdx + 5).trim();
        String setPart;
        String wherePart = null;
        int whereIdx = indexOfKeyword(afterSet, " WHERE ");
        if (whereIdx >= 0) {
            setPart = afterSet.substring(0, whereIdx).trim();
            wherePart = afterSet.substring(whereIdx + 7).trim();
        } else {
            setPart = afterSet;
        }
        p.table = requireTable(schema, tableName, s);
        for (String raw : setPart.split(",")) {
            Matcher m = ASSIGN.matcher(raw.trim());
            if (!m.matches()) throw new SQLException("Unsupported UPDATE assignment: " + raw);
            String col = m.group(1).toLowerCase(Locale.ROOT);
            requireColumn(p.table, col, s);
            Object value = cursor.next();
            p.set.put(col, value);
            cursor.bound.add(p.table.convertForSqlBind(col, value));
        }
        parseWhere(wherePart, p, cursor, s);
        p.boundParams = cursor.bound.toArray();
        return p;
    }

    private static Parsed parseDelete(String s, StorageSchema schema, Cursor cursor) throws SQLException {
        Parsed p = new Parsed();
        p.kind = Kind.DELETE;
        if (!startsWith(s, "DELETE FROM ")) throw new SQLException("Invalid DELETE: " + s);
        String rest = s.substring("DELETE FROM ".length()).trim();
        int whereIdx = indexOfKeyword(rest, " WHERE ");
        if (whereIdx < 0) throw new SQLException("DELETE requires WHERE: " + s);
        String tableName = rest.substring(0, whereIdx).trim();
        String wherePart = rest.substring(whereIdx + 7).trim();
        p.table = requireTable(schema, tableName, s);
        parseWhere(wherePart, p, cursor, s);
        p.boundParams = cursor.bound.toArray();
        return p;
    }

    private static void parseWhere(String wherePart, Parsed p, Cursor cursor, String sql) throws SQLException {
        if (wherePart == null || wherePart.isEmpty()) return;
        for (String cond : wherePart.split("(?i)\\s+AND\\s+")) {
            Matcher m = WHERE_COND.matcher(cond.trim());
            if (!m.matches()) throw new SQLException("Unsupported WHERE condition: " + cond + " in " + sql);
            String col = m.group(1).toLowerCase(Locale.ROOT);
            requireColumn(p.table, col, sql);
            Object value = cursor.next();
            p.where.put(col, value);
            cursor.bound.add(p.table.convertForSqlBind(col, value));
        }
    }

    /** 为指定 SQL 方言生成 INSERT 语句（MySQL 保留 UPSERT 语法，SQLite / PostgreSQL 改写为 ON CONFLICT）。 */
    static String insertSql(Parsed p, String dialect) {
        String cols = String.join(",", p.columns);
        String placeholders = String.join(",", Collections.nCopies(p.columns.size(), "?"));
        if (p.ignore) {
            return switch (dialect) {
                case "mysql" -> "INSERT IGNORE INTO " + p.table.name + " (" + cols + ") VALUES (" + placeholders + ")";
                case "sqlite" -> "INSERT OR IGNORE INTO " + p.table.name + " (" + cols + ") VALUES (" + placeholders + ")";
                default -> "INSERT INTO " + p.table.name + " (" + cols + ") VALUES (" + placeholders + ") ON CONFLICT DO NOTHING";
            };
        }
        if (!p.onDuplicate.isEmpty()) {
            List<String> sets = new ArrayList<>();
            if (dialect.equals("mysql")) {
                for (Map.Entry<String, String> e : p.onDuplicate.entrySet()) {
                    sets.add(e.getKey() + "=VALUES(" + e.getValue() + ")");
                }
                return "INSERT INTO " + p.table.name + " (" + cols + ") VALUES (" + placeholders
                        + ") ON DUPLICATE KEY UPDATE " + String.join(",", sets);
            }
            for (Map.Entry<String, String> e : p.onDuplicate.entrySet()) {
                sets.add(e.getKey() + "=EXCLUDED." + e.getValue());
            }
            String conflict = "(" + String.join(",", p.table.primaryKey) + ")";
            return "INSERT INTO " + p.table.name + " (" + cols + ") VALUES (" + placeholders
                    + ") ON CONFLICT" + conflict + " DO UPDATE SET " + String.join(",", sets);
        }
        return "INSERT INTO " + p.table.name + " (" + cols + ") VALUES (" + placeholders + ")";
    }

    private static StorageSchema.Table requireTable(StorageSchema schema, String name, String sql) throws SQLException {
        StorageSchema.Table table = schema.table(name);
        if (table == null) throw new SQLException("Unknown table '" + name + "' in: " + sql);
        return table;
    }

    private static void requireColumn(StorageSchema.Table table, String col, String sql) throws SQLException {
        if (table.column(col) == null) throw new SQLException("Unknown column '" + col + "' in table " + table.name + ": " + sql);
    }

    private static boolean startsWith(String s, String prefix) {
        return s.regionMatches(true, 0, prefix, 0, prefix.length());
    }

    private static int indexOfKeyword(String s, String keyword) {
        return s.toUpperCase(Locale.ROOT).indexOf(keyword.toUpperCase(Locale.ROOT));
    }

    private static final class Cursor {
        final Object[] params;
        final List<Object> bound = new ArrayList<>();
        int pos;

        Cursor(Object[] params) {
            this.params = params;
        }

        Object next() throws SQLException {
            if (pos >= params.length) throw new SQLException("Not enough SQL parameters");
            return params[pos++];
        }
    }
}
