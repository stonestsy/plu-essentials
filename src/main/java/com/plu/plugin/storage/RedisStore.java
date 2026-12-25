package com.plu.plugin.storage;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Redis 行存储：每张表一个 Hash（key = 表名，field = 主键，value = JSON 行），
 * 自增 ID 使用 INCR 计数器。通过在内存中过滤实现插件所需的查询。
 */
final class RedisStore implements NoSqlStore {

    private static final Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    private final RedisClient client;
    private final Gson gson = new Gson();
    private long lastInsertId;

    RedisStore(RedisClient client) {
        this.client = client;
    }

    @Override
    public List<Object[]> select(StorageSchema.Table table, List<String> columns, Map<String, Object> where,
                                 String orderBy, boolean desc, Integer limit) throws SQLException {
        Map<String, Map<String, Object>> rows;
        try {
            rows = loadAll(table);
        } catch (IOException e) {
            throw new SQLException("Redis select failed: " + e.getMessage(), e);
        }
        List<Map<String, Object>> matched = new ArrayList<>();
        for (Map<String, Object> row : rows.values()) {
            if (matches(table, row, where)) matched.add(row);
        }
        if (orderBy != null) {
            Comparator<Map<String, Object>> cmp = (a, b) -> compareValues(a.get(orderBy), b.get(orderBy));
            if (desc) cmp = cmp.reversed();
            matched.sort(cmp);
        }
        if (limit != null && limit >= 0 && matched.size() > limit) {
            matched = new ArrayList<>(matched.subList(0, limit));
        }
        List<Object[]> out = new ArrayList<>(matched.size());
        for (Map<String, Object> row : matched) out.add(table.toRow(row, columns));
        return out;
    }

    @Override
    public int insert(StorageSchema.Table table, Map<String, Object> rawRow, boolean ignore,
                      Map<String, String> onDuplicate) throws SQLException {
        try {
            Map<String, Object> row = normalizeRow(table, rawRow);
            if (table.autoIncrement != null && !row.containsKey(table.autoIncrement)) {
                Object seq = client.command("INCR", table.name + ":seq");
                long id = seq instanceof Number n ? n.longValue() : 1L;
                row.put(table.autoIncrement, (int) id);
                lastInsertId = id;
            }
            String field = table.pkKey(row);
            Object existingRaw = client.command("HGET", table.name, field);
            if (existingRaw != null) {
                if (ignore) return 0;
                if (!onDuplicate.isEmpty()) {
                    Map<String, Object> existing = parseRow(table, String.valueOf(existingRaw));
                    for (Map.Entry<String, String> e : onDuplicate.entrySet()) {
                        existing.put(e.getKey(), row.get(e.getValue()));
                    }
                    Map<String, Object> toStore = normalizeRow(table, existing);
                    client.command("HSET", table.name, field, gson.toJson(toStore));
                    return 1;
                }
                throw new SQLException("Duplicate key in " + table.name + ": " + field);
            }
            client.command("HSET", table.name, field, gson.toJson(row));
            return 1;
        } catch (IOException e) {
            throw new SQLException("Redis insert failed: " + e.getMessage(), e);
        }
    }

    @Override
    public int update(StorageSchema.Table table, Map<String, Object> rawSet, Map<String, Object> where) throws SQLException {
        try {
            Map<String, Map<String, Object>> rows = loadAll(table);
            int changed = 0;
            for (Map.Entry<String, Map<String, Object>> entry : rows.entrySet()) {
                Map<String, Object> row = entry.getValue();
                if (!matches(table, row, where)) continue;
                for (Map.Entry<String, Object> e : rawSet.entrySet()) {
                    String col = e.getKey().toLowerCase(Locale.ROOT);
                    row.put(col, table.convertForStore(col, e.getValue()));
                }
                Map<String, Object> toStore = normalizeRow(table, row);
                client.command("HSET", table.name, entry.getKey(), gson.toJson(toStore));
                changed++;
            }
            return changed;
        } catch (IOException e) {
            throw new SQLException("Redis update failed: " + e.getMessage(), e);
        }
    }

    @Override
    public int delete(StorageSchema.Table table, Map<String, Object> where) throws SQLException {
        try {
            Map<String, Map<String, Object>> rows = loadAll(table);
            int deleted = 0;
            for (Map.Entry<String, Map<String, Object>> entry : rows.entrySet()) {
                if (matches(table, entry.getValue(), where)) {
                    client.command("HDEL", table.name, entry.getKey());
                    deleted++;
                }
            }
            return deleted;
        } catch (IOException e) {
            throw new SQLException("Redis delete failed: " + e.getMessage(), e);
        }
    }

    @Override
    public long getLastInsertId() {
        return lastInsertId;
    }

    @Override
    public void close() {
        client.close();
    }

    private Map<String, Object> normalizeRow(StorageSchema.Table table, Map<String, Object> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (StorageSchema.Column c : table.columns) {
            if (raw.containsKey(c.name)) out.put(c.name, table.convertForStore(c.name, raw.get(c.name)));
        }
        return out;
    }

    private Map<String, Object> parseRow(StorageSchema.Table table, String json) {
        Map<String, Object> raw = gson.fromJson(json, MAP_TYPE);
        Map<String, Object> row = new LinkedHashMap<>();
        if (raw == null) return row;
        for (StorageSchema.Column c : table.columns) {
            if (raw.containsKey(c.name)) row.put(c.name, table.convertFromStore(c.name, raw.get(c.name)));
        }
        return row;
    }

    private Map<String, Map<String, Object>> loadAll(StorageSchema.Table table) throws IOException {
        Object reply = client.command("HGETALL", table.name);
        Map<String, Map<String, Object>> out = new LinkedHashMap<>();
        if (reply instanceof List<?> list) {
            for (int i = 0; i + 1 < list.size(); i += 2) {
                String field = String.valueOf(list.get(i));
                String json = String.valueOf(list.get(i + 1));
                try {
                    out.put(field, parseRow(table, json));
                } catch (RuntimeException e) {
                    throw new IOException("Invalid JSON for " + table.name + "/" + field + ": " + e.getMessage(), e);
                }
            }
        }
        return out;
    }

    private boolean matches(StorageSchema.Table table, Map<String, Object> row, Map<String, Object> where) {
        if (where == null) return true;
        for (Map.Entry<String, Object> e : where.entrySet()) {
            String col = e.getKey().toLowerCase(Locale.ROOT);
            Object expected = table.convertForStore(col, e.getValue());
            Object actual = table.convertForStore(col, row.get(col));
            if (!Objects.equals(expected, actual)) return false;
        }
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int compareValues(Object a, Object b) {
        if (a == null && b == null) return 0;
        if (a == null) return -1;
        if (b == null) return 1;
        if (a instanceof Number na && b instanceof Number nb) return Double.compare(na.doubleValue(), nb.doubleValue());
        if (a instanceof Comparable ca && a.getClass().isInstance(b)) return ca.compareTo(b);
        return String.valueOf(a).compareTo(String.valueOf(b));
    }
}
