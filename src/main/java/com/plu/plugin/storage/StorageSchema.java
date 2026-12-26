package com.plu.plugin.storage;

import com.plu.plugin.util.Values;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 统一描述插件的所有数据表结构：既用于生成 MySQL / PostgreSQL / SQLite 的建表语句，
 * 也用于 MongoDB / Redis 行存储模拟时的主键、字段类型与值转换。
 */
public final class StorageSchema {

    public enum ColType { STRING, TEXT, INT, BIGINT, DOUBLE, FLOAT, BOOL }

    public static final class Column {
        public final String name;
        public final ColType type;
        public final int length;

        Column(String name, ColType type, int length) {
            this.name = name;
            this.type = type;
            this.length = length;
        }
    }

    public static final class Table {
        public final String suffix;
        public final String name;
        public final List<Column> columns;
        public final Map<String, Column> byName;
        public final List<String> primaryKey;
        public final String autoIncrement;

        Table(String suffix, String name, List<Column> columns, List<String> primaryKey, String autoIncrement) {
            this.suffix = suffix;
            this.name = name;
            this.columns = Collections.unmodifiableList(columns);
            Map<String, Column> map = new LinkedHashMap<>();
            for (Column c : columns) map.put(c.name, c);
            this.byName = Collections.unmodifiableMap(map);
            this.primaryKey = Collections.unmodifiableList(primaryKey);
            this.autoIncrement = autoIncrement;
        }

        public Column column(String col) {
            return col == null ? null : byName.get(col.toLowerCase(Locale.ROOT));
        }

        /** 规范化为 MongoDB / Redis 中存储的值类型。 */
        public Object convertForStore(String col, Object value) {
            Column c = column(col);
            return c == null ? value : StorageSchema.convertForStore(c.type, value);
        }

        /** 从 MongoDB / Redis 读出的值规范化为 JDBC 读取时常见类型。 */
        public Object convertFromStore(String col, Object value) {
            Column c = column(col);
            return c == null ? value : StorageSchema.convertFromRead(c.type, value);
        }

        /** 绑定 JDBC 参数时使用的类型（布尔统一绑定为 0/1 整数，兼容所有 SQL 后端）。 */
        public Object convertForSqlBind(String col, Object value) {
            Column c = column(col);
            if (c == null) return value;
            if (value == null) return null;
            return switch (c.type) {
                case STRING, TEXT -> String.valueOf(value);
                case INT -> Values.asInt(value, 0);
                case BIGINT -> Values.asLong(value, 0L);
                case DOUBLE -> Values.asDouble(value, 0);
                case FLOAT -> (float) Values.asDouble(value, 0);
                case BOOL -> Values.asBool(value, false) ? 1 : 0;
            };
        }

        public Object[] toRow(Map<String, Object> row, List<String> selectColumns) {
            Object[] out = new Object[selectColumns.size()];
            for (int i = 0; i < selectColumns.size(); i++) {
                String col = selectColumns.get(i);
                out[i] = convertFromStore(col, row.get(col));
            }
            return out;
        }

        /** 主键字符串（Redis Hash field 等场景使用）。 */
        public String pkKey(Map<String, Object> storeRow) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < primaryKey.size(); i++) {
                if (i > 0) sb.append('\u0001');
                String col = primaryKey.get(i);
                Object v = convertForStore(col, storeRow.get(col));
                sb.append(v == null ? "" : String.valueOf(v));
            }
            return sb.toString();
        }

        /** MongoDB _id：单主键保留原始类型，联合主键使用拼接字符串。 */
        public Object pkId(Map<String, Object> storeRow) {
            if (primaryKey.size() == 1) {
                String col = primaryKey.get(0);
                Object v = convertForStore(col, storeRow.get(col));
                return v == null ? "" : v;
            }
            return pkKey(storeRow);
        }
    }

    private final String prefix;
    private final Map<String, Table> tables = new LinkedHashMap<>();

    public StorageSchema(String prefix) {
        this.prefix = prefix == null ? "plu_" : prefix;
        defineTables();
    }

    public String getPrefix() {
        return prefix;
    }

    public Table table(String fullName) {
        return tables.get(fullName);
    }

    public Table tableBySuffix(String suffix) {
        return tables.get(prefix + suffix);
    }

    public List<Table> all() {
        return new ArrayList<>(tables.values());
    }

    // ---------------- 值转换 ----------------

    public static Object convertForStore(ColType type, Object value) {
        if (value == null) return null;
        return switch (type) {
            case STRING, TEXT -> String.valueOf(value);
            case INT -> Values.asInt(value, 0);
            case BIGINT -> Values.asLong(value, 0L);
            case DOUBLE -> Values.asDouble(value, 0);
            case FLOAT -> Values.asDouble(value, 0);
            case BOOL -> Values.asBool(value, false) ? 1 : 0;
        };
    }

    public static Object convertFromRead(ColType type, Object value) {
        if (value == null) return null;
        return switch (type) {
            case STRING, TEXT -> value instanceof String s ? s : String.valueOf(value);
            case INT -> Values.asInt(value, 0);
            case BIGINT -> Values.asLong(value, 0L);
            case DOUBLE -> Values.asDouble(value, 0);
            case FLOAT -> (float) Values.asDouble(value, 0);
            case BOOL -> Values.asBool(value, false);
        };
    }

    // ---------------- 表结构定义 ----------------

    private void defineTables() {
        add(table("bans", null, pk("uuid"),
                str("uuid", 36), str("name", 64), str("reason", 255), str("banner", 64),
                big("created"), big("expires")));
        add(table("warps", null, pk("name"),
                str("name", 64), str("world", 64), dbl("x"), dbl("y"), dbl("z"),
                flt("yaw"), flt("pitch")));
        add(table("tasks", "id", pk("id"),
                integer("id"), str("name", 64), str("command", 255), str("cron", 64),
                bool("enabled"), big("last_run")));
        add(table("homes", null, pk("uuid", "name"),
                str("uuid", 36), str("name", 64), str("world", 64), dbl("x"), dbl("y"), dbl("z"),
                flt("yaw"), flt("pitch")));
        add(table("ipbans", null, pk("ip"),
                str("ip", 64), str("reason", 255), str("banner", 64), big("created"), big("expires")));
        add(table("whitelist", null, pk("uuid"),
                str("uuid", 36), str("name", 64)));
        add(table("chatlog", "id", pk("id"),
                integer("id"), big("time"), str("name", 64), str("uuid", 36),
                str("world", 64), text("message")));
        add(table("playerstats", null, pk("uuid"),
                str("uuid", 36), str("name", 64), big("first_join"), big("last_seen"), big("playtime")));
        add(table("market", null, pk("id"),
                integer("id"), str("seller", 36), str("seller_name", 64), text("item"),
                dbl("price"), big("created")));
        add(table("claims", null, pk("id"),
                integer("id"), str("owner", 36), str("owner_name", 64), str("world", 64),
                integer("min_x"), integer("min_z"), integer("max_x"), integer("max_z"), big("created")));
        add(table("accounts", null, pk("uuid"),
                str("uuid", 36), str("name", 64), str("salt", 64), str("hash", 128), big("registered")));
        add(table("redeem_codes", null, pk("code"),
                str("code", 64), dbl("amount"), integer("max_uses"), integer("used_count"),
                big("expires"), big("created"), str("creator", 64), bool("enabled")));
        add(table("redeem_uses", null, pk("code", "uuid"),
                str("code", 64), str("uuid", 36), big("used_at")));
        add(table("balances", null, pk("uuid"),
                str("uuid", 36), str("name", 64), dbl("balance"), big("updated")));
        add(table("groups", null, pk("name"),
                str("name", 64), str("prefix", 64), integer("weight"), text("permissions"),
                str("parent", 64), text("limits")));
        add(table("player_groups", null, pk("uuid", "group_name"),
                str("uuid", 36), str("group_name", 64)));
        add(table("player_limits", null, pk("uuid", "limit_key"),
                str("uuid", 36), str("limit_key", 64), integer("value")));
        add(table("pay_orders", null, pk("no"),
                str("no", 40), str("uuid", 36), str("player", 64), str("package_id", 32),
                big("amount_fen"), dbl("coins"), str("status", 16), big("created"), big("paid_at"),
                str("openid", 64), str("prepay_id", 128), str("transaction_id", 64)));
        add(table("nicknames", null, pk("uuid"),
                str("uuid", 36), str("name", 64), str("nick", 64), big("updated")));
        add(table("npcs", null, pk("id"),
                str("id", 16), str("name", 64), str("type", 32), str("world", 64),
                dbl("x"), dbl("y"), dbl("z"), flt("yaw"), flt("pitch"),
                str("action_type", 16), str("action_value", 255), str("skin", 64),
                bool("citizens"), integer("citizens_id"), str("entity_uuid", 36)));
        add(table("signs", null, pk("world", "x", "y", "z"),
                str("world", 64), integer("x"), integer("y"), integer("z"),
                str("command", 255), str("permission", 64), str("creator", 64), big("created")));
    }

    private void add(TableDef def) {
        List<String> pk = Arrays.asList(def.pk);
        List<Column> cols = new ArrayList<>(Arrays.asList(def.columns));
        if (def.autoIncrement != null && cols.stream().noneMatch(c -> c.name.equals(def.autoIncrement))) {
            throw new IllegalStateException("Auto-increment column missing for table " + def.name);
        }
        tables.put(def.name, new Table(def.suffix, def.name, cols, pk, def.autoIncrement));
    }

    private TableDef table(String suffix, String autoIncrement, String[] pk, Column... columns) {
        return new TableDef(suffix, autoIncrement, pk, columns);
    }

    private static String[] pk(String... cols) {
        return cols;
    }

    private static Column str(String name, int len) { return new Column(name, ColType.STRING, len); }
    private static Column text(String name) { return new Column(name, ColType.TEXT, 0); }
    private static Column integer(String name) { return new Column(name, ColType.INT, 0); }
    private static Column big(String name) { return new Column(name, ColType.BIGINT, 0); }
    private static Column dbl(String name) { return new Column(name, ColType.DOUBLE, 0); }
    private static Column flt(String name) { return new Column(name, ColType.FLOAT, 0); }
    private static Column bool(String name) { return new Column(name, ColType.BOOL, 0); }

    private final class TableDef {
        final String suffix;
        final String name;
        final String autoIncrement;
        final String[] pk;
        final Column[] columns;

        TableDef(String suffix, String autoIncrement, String[] pk, Column[] columns) {
            this.suffix = suffix;
            this.name = prefix + suffix;
            this.autoIncrement = autoIncrement;
            this.pk = pk;
            this.columns = columns;
        }
    }
}
