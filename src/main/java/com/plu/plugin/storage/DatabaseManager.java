package com.plu.plugin.storage;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import com.plu.plugin.Main;
import org.bson.Document;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 数据存储管理器：支持 YAML（database.enabled=false 时由各管理器使用）、
 * MySQL、PostgreSQL、SQLite（JDBC）以及 MongoDB、Redis（NoSQL 行存储）。
 * 启动时自动建表（SQL 后端），对上层管理器保持统一的 query/update 接口。
 */
public class DatabaseManager {

    private final Main plugin;
    private Connection connection;
    private NoSqlStore noSqlStore;
    private boolean enabled = false;
    private String prefix = "plu_";
    private String type = "mysql";
    private StorageSchema schema;
    private long lastInsertId = 0;
    private String connectionInfo = "";

    public DatabaseManager(Main plugin) {
        this.plugin = plugin;
    }

    public synchronized boolean connect() {
        return connect(true);
    }

    /** 重载配置时调用；logDisabled 为 false 时不重复输出“Database disabled”日志。 */
    public synchronized boolean connect(boolean logDisabled) {
        if (!plugin.getConfig().getBoolean("database.enabled", false)) {
            closeResources();
            enabled = false;
            if (logDisabled) plugin.getLogger().info("Database disabled, using YAML storage.");
            return false;
        }
        closeResources();
        enabled = false;
        prefix = plugin.getConfig().getString("database.table-prefix", "plu_");
        if (prefix == null || prefix.isBlank()) prefix = "plu_";
        type = normalizeType(plugin.getConfig().getString("database.type", "mysql"));
        schema = new StorageSchema(prefix);
        lastInsertId = 0;
        connectionInfo = "";
        try {
            switch (type) {
                case "mysql", "postgresql", "sqlite" -> connectJdbc();
                case "mongodb" -> connectMongo();
                case "redis" -> connectRedis();
                default -> {
                    plugin.getLogger().severe("Unsupported database type: " + type
                            + " (supported: mysql, postgresql, sqlite, mongodb, redis). Falling back to YAML storage.");
                    return false;
                }
            }
            enabled = true;
            plugin.getLogger().info("Connected to " + getDisplayName() + ": " + connectionInfo);
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to connect to " + getDisplayName() + ": " + e.getMessage());
            closeResources();
            enabled = false;
            return false;
        }
    }

    public synchronized void disconnect() {
        closeResources();
        enabled = false;
    }

    public boolean isEnabled() { return enabled; }

    public String getPrefix() { return prefix; }

    /** 规范化后的存储类型：mysql / postgresql / sqlite / mongodb / redis。 */
    public String getType() { return type; }

    /** 当前配置的数据库后端展示名称（未启用数据库时由调用方展示 YAML）。 */
    public String getDisplayName() {
        return switch (type) {
            case "mysql" -> "MySQL";
            case "postgresql" -> "PostgreSQL";
            case "sqlite" -> "SQLite";
            case "mongodb" -> "MongoDB";
            case "redis" -> "Redis";
            default -> type;
        };
    }

    public synchronized Connection getConnection() throws SQLException {
        if (noSqlStore != null) throw new SQLException("Backend " + type + " does not expose a JDBC connection");
        if (!enabled || connection == null || connection.isClosed()) throw new SQLException("Database is not connected");
        return connection;
    }

    // ---------------- 后端连接 ----------------

    private static String normalizeType(String raw) {
        if (raw == null) return "mysql";
        String t = raw.trim().toLowerCase(Locale.ROOT);
        return switch (t) {
            case "postgres", "postgresql", "pg" -> "postgresql";
            case "sqlite3", "sqlite" -> "sqlite";
            case "mongo", "mongodb" -> "mongodb";
            case "redis", "rediss" -> "redis";
            case "mariadb" -> "mysql";
            default -> t;
        };
    }

    private static int defaultPort(String type) {
        return switch (type) {
            case "postgresql" -> 5432;
            case "mongodb" -> 27017;
            case "redis" -> 6379;
            default -> 3306;
        };
    }

    private void connectJdbc() throws Exception {
        String host = plugin.getConfig().getString("database.host", "localhost");
        int port = plugin.getConfig().getInt("database.port", 0);
        if (port <= 0) port = defaultPort(type);
        String db = plugin.getConfig().getString("database.database", "pluessentials");
        if (db == null) db = "pluessentials";
        String user = plugin.getConfig().getString("database.username", "root");
        String pass = plugin.getConfig().getString("database.password", "");
        String uri = plugin.getConfig().getString("database.uri", "");
        uri = uri == null ? "" : uri.trim();

        if (type.equals("sqlite")) {
            String url;
            if (uri.startsWith("jdbc:sqlite:")) {
                url = uri;
                connectionInfo = uri.substring("jdbc:sqlite:".length());
            } else {
                String file = plugin.getConfig().getString("database.sqlite-file", "pluessentials.db");
                if (file == null || file.isBlank()) file = "pluessentials.db";
                File f = new File(file);
                if (!f.isAbsolute()) f = new File(plugin.getDataFolder(), file);
                File parent = f.getParentFile();
                if (parent != null && !parent.exists() && !parent.mkdirs()) {
                    throw new IOException("Cannot create SQLite directory: " + parent);
                }
                url = "jdbc:sqlite:" + f.getAbsolutePath();
                connectionInfo = f.getAbsolutePath();
            }
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection(url);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA busy_timeout = 5000");
            }
        } else {
            String driver;
            String url;
            if (type.equals("mysql")) {
                driver = "com.mysql.cj.jdbc.Driver";
                url = uri.startsWith("jdbc:mysql:") ? uri
                        : "jdbc:mysql://" + host + ":" + port + "/" + db
                        + "?useSSL=false&autoReconnect=true&useUnicode=true&characterEncoding=utf8&serverTimezone=UTC";
            } else {
                driver = "org.postgresql.Driver";
                url = uri.startsWith("jdbc:postgresql:") ? uri
                        : "jdbc:postgresql://" + host + ":" + port + "/" + db;
            }
            Class.forName(driver);
            connection = DriverManager.getConnection(url, user, pass == null ? "" : pass);
            connectionInfo = db + " @ " + host + ":" + port;
        }
        createTables();
    }

    private void connectMongo() throws Exception {
        String dbName = plugin.getConfig().getString("database.database", "pluessentials");
        if (dbName == null || dbName.isBlank()) dbName = "pluessentials";
        String uri = plugin.getConfig().getString("database.uri", "");
        uri = uri == null ? "" : uri.trim();
        String host = plugin.getConfig().getString("database.host", "localhost");
        int port = plugin.getConfig().getInt("database.port", 0);
        if (port <= 0) port = 27017;
        String user = plugin.getConfig().getString("database.username", "");
        String pass = plugin.getConfig().getString("database.password", "");
        String connStr;
        if (!uri.isEmpty()) {
            connStr = (uri.startsWith("mongodb://") || uri.startsWith("mongodb+srv://")) ? uri : "mongodb://" + uri;
            try {
                ConnectionString cs = new ConnectionString(connStr);
                if (cs.getDatabase() != null && !cs.getDatabase().isBlank()) dbName = cs.getDatabase();
            } catch (Exception ignored) {
                // 让 MongoClients 抛出更具体的连接错误
            }
        } else if (user != null && !user.isBlank()) {
            connStr = "mongodb://" + urlEncode(user) + ":" + urlEncode(pass == null ? "" : pass)
                    + "@" + host + ":" + port + "/";
        } else {
            connStr = "mongodb://" + host + ":" + port + "/";
        }
        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString(connStr))
                .applyToClusterSettings(b -> b.serverSelectionTimeout(10, TimeUnit.SECONDS))
                .build();
        MongoClient client = MongoClients.create(settings);
        try {
            MongoDatabase database = client.getDatabase(dbName);
            database.runCommand(new Document("ping", 1));
            noSqlStore = new MongoStore(client, database, prefix);
            connectionInfo = dbName + " @ " + host + ":" + port;
        } catch (Exception e) {
            try { client.close(); } catch (Exception ignored) {}
            throw e;
        }
    }

    private void connectRedis() throws Exception {
        String host = plugin.getConfig().getString("database.host", "localhost");
        int port = plugin.getConfig().getInt("database.port", 0);
        if (port <= 0) port = 6379;
        String user = plugin.getConfig().getString("database.username", "");
        String pass = plugin.getConfig().getString("database.password", "");
        int dbIndex = plugin.getConfig().getInt("database.redis-database", 0);
        boolean ssl = false;
        String uri = plugin.getConfig().getString("database.uri", "");
        uri = uri == null ? "" : uri.trim();
        if (!uri.isEmpty()) {
            if (!uri.contains("://")) uri = "redis://" + uri;
            URI u;
            try {
                u = new URI(uri);
            } catch (URISyntaxException e) {
                throw new IOException("Invalid Redis URI: " + e.getMessage(), e);
            }
            ssl = "rediss".equalsIgnoreCase(u.getScheme());
            if (!"redis".equalsIgnoreCase(u.getScheme()) && !ssl) {
                throw new IOException("Unsupported Redis URI scheme: " + u.getScheme());
            }
            if (u.getHost() != null && !u.getHost().isBlank()) host = u.getHost();
            if (u.getPort() > 0) port = u.getPort();
            String userInfo = u.getRawUserInfo();
            if (userInfo != null && !userInfo.isEmpty()) {
                int colon = userInfo.indexOf(':');
                if (colon >= 0) {
                    String rawUser = userInfo.substring(0, colon);
                    if (!rawUser.isEmpty()) user = percentDecode(rawUser);
                    pass = percentDecode(userInfo.substring(colon + 1));
                } else {
                    pass = percentDecode(userInfo);
                }
            }
            String path = u.getPath();
            if (path != null && path.length() > 1) {
                try {
                    dbIndex = Integer.parseInt(path.substring(1));
                } catch (NumberFormatException ignored) {}
            }
        }
        int timeoutMs = plugin.getConfig().getInt("database.timeout-ms", 5000);
        RedisClient client = new RedisClient(host, port, timeoutMs, ssl);
        try {
            if (pass != null && !pass.isEmpty()) {
                Object auth = (user != null && !user.isBlank())
                        ? client.command("AUTH", user, pass) : client.command("AUTH", pass);
                if (!"OK".equals(auth)) {
                    throw new IOException("Redis AUTH failed");
                }
            }
            int selectDb = Math.max(0, dbIndex);
            Object sel = client.command("SELECT", String.valueOf(selectDb));
            if (!"OK".equals(sel)) {
                throw new IOException("Redis SELECT failed");
            }
            Object pong = client.command("PING");
            if (!"PONG".equals(pong)) {
                throw new IOException("Redis PING failed");
            }
            noSqlStore = new RedisStore(client);
            connectionInfo = host + ":" + port + " db=" + selectDb;
        } catch (Exception e) {
            client.close();
            throw e;
        }
    }

    private void closeResources() {
        if (connection != null) {
            try { connection.close(); } catch (SQLException ignored) {}
            connection = null;
        }
        if (noSqlStore != null) {
            try { noSqlStore.close(); } catch (Exception ignored) {}
            noSqlStore = null;
        }
    }

    // ---------------- 建表（SQL 后端） ----------------

    private void createTables() throws SQLException {
        try (Statement st = connection.createStatement()) {
            for (StorageSchema.Table table : schema.all()) {
                st.executeUpdate(createTableSql(table));
            }
        }
        migrateColumns();
    }

    /** 旧版本数据库缺少新增列时自动补齐（CREATE TABLE IF NOT EXISTS 不会修改已存在的表）。 */
    private void migrateColumns() {
        for (StorageSchema.Table table : schema.all()) {
            Set<String> existing = readColumns(table);
            if (existing.isEmpty()) continue;
            for (StorageSchema.Column c : table.columns) {
                if (existing.contains(c.name.toLowerCase(Locale.ROOT))) continue;
                String sql = "ALTER TABLE " + table.name + " ADD COLUMN " + c.name + " " + sqlType(c);
                try (Statement st = connection.createStatement()) {
                    st.executeUpdate(sql);
                    plugin.getLogger().info("Database migration: added column " + table.name + "." + c.name);
                } catch (SQLException e) {
                    plugin.getLogger().warning("Failed to add column " + table.name + "." + c.name + ": " + e.getMessage());
                }
            }
        }
    }

    /** 读取表已有列名（小写）；读取失败时返回空集合，调用方据此跳过迁移。 */
    private Set<String> readColumns(StorageSchema.Table table) {
        Set<String> columns = new HashSet<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM " + table.name + " LIMIT 0")) {
            ResultSetMetaData md = rs.getMetaData();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                columns.add(md.getColumnName(i).toLowerCase(Locale.ROOT));
            }
        } catch (SQLException ignored) {
            // 忽略：表可能刚创建失败，后续查询会给出更明确的错误
        }
        return columns;
    }

    private String createTableSql(StorageSchema.Table table) {
        StringBuilder sb = new StringBuilder("CREATE TABLE IF NOT EXISTS ").append(table.name).append(" (");
        boolean first = true;
        for (StorageSchema.Column c : table.columns) {
            if (!first) sb.append(", ");
            first = false;
            if (table.autoIncrement != null && c.name.equals(table.autoIncrement)) {
                sb.append(c.name).append(switch (type) {
                    case "postgresql" -> " SERIAL PRIMARY KEY";
                    case "sqlite" -> " INTEGER PRIMARY KEY AUTOINCREMENT";
                    default -> " INT AUTO_INCREMENT PRIMARY KEY";
                });
                continue;
            }
            sb.append(c.name).append(' ').append(sqlType(c));
            if (table.primaryKey.size() == 1 && table.primaryKey.get(0).equals(c.name)) {
                sb.append(" PRIMARY KEY");
            }
        }
        if (table.primaryKey.size() > 1) {
            sb.append(", PRIMARY KEY (").append(String.join(", ", table.primaryKey)).append(')');
        }
        sb.append(')');
        return sb.toString();
    }

    private String sqlType(StorageSchema.Column c) {
        return switch (c.type) {
            case STRING -> "VARCHAR(" + c.length + ")";
            case TEXT -> "TEXT";
            case INT -> type.equals("sqlite") ? "INTEGER" : "INT";
            case BIGINT -> "BIGINT";
            case DOUBLE -> type.equals("sqlite") ? "REAL" : type.equals("postgresql") ? "DOUBLE PRECISION" : "DOUBLE";
            case FLOAT -> type.equals("sqlite") ? "REAL" : type.equals("postgresql") ? "REAL" : "FLOAT";
            case BOOL -> type.equals("mysql") ? "TINYINT(1)" : type.equals("postgresql") ? "SMALLINT" : "INTEGER";
        };
    }

    // ---------------- 统一 query / update ----------------

    public synchronized int update(String sql, Object... params) throws SQLException {
        ensureConnected();
        SqlParser.Parsed p = SqlParser.parse(sql, params, schema);
        if (p.kind == SqlParser.Kind.SELECT) {
            throw new SQLException("Not an update statement: " + sql);
        }
        if (noSqlStore != null) {
            int result = switch (p.kind) {
                case INSERT -> noSqlStore.insert(p.table, p.row, p.ignore, p.onDuplicate);
                case UPDATE -> noSqlStore.update(p.table, p.set, p.where);
                case DELETE -> noSqlStore.delete(p.table, p.where);
                default -> throw new SQLException("Unsupported statement: " + sql);
            };
            lastInsertId = noSqlStore.getLastInsertId();
            return result;
        }
        return executeUpdateJdbc(p, sql);
    }

    public synchronized List<Object[]> query(String sql, Object... params) throws SQLException {
        ensureConnected();
        if (SqlParser.isLastInsertIdQuery(sql)) {
            List<Object[]> rows = new ArrayList<>(1);
            rows.add(new Object[]{lastInsertId});
            return rows;
        }
        SqlParser.Parsed p = SqlParser.parse(sql, params, schema);
        if (p.kind != SqlParser.Kind.SELECT) {
            throw new SQLException("Not a query: " + sql);
        }
        if (noSqlStore != null) {
            return noSqlStore.select(p.table, p.columns, p.where, p.orderBy, p.desc, p.limit);
        }
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, p.boundParams);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                int cols = md.getColumnCount();
                List<Object[]> rows = new ArrayList<>();
                while (rs.next()) {
                    Object[] row = new Object[cols];
                    for (int i = 0; i < cols; i++) {
                        Object raw = rs.getObject(i + 1);
                        String col = i < p.columns.size() ? p.columns.get(i) : null;
                        row[i] = col == null ? raw : p.table.convertFromStore(col, raw);
                    }
                    rows.add(row);
                }
                return rows;
            }
        }
    }

    private int executeUpdateJdbc(SqlParser.Parsed p, String originalSql) throws SQLException {
        String execSql = p.kind == SqlParser.Kind.INSERT ? SqlParser.insertSql(p, type) : originalSql;
        boolean captureKey = p.kind == SqlParser.Kind.INSERT && p.table.autoIncrement != null;
        try (PreparedStatement ps = createUpdateStatement(execSql, captureKey, p.table)) {
            bind(ps, p.boundParams);
            int rows = ps.executeUpdate();
            if (captureKey) captureGeneratedKey(ps);
            return rows;
        }
    }

    private PreparedStatement createUpdateStatement(String sql, boolean captureKey, StorageSchema.Table table)
            throws SQLException {
        if (!captureKey || type.equals("sqlite") || type.equals("mysql")) return connection.prepareStatement(sql);
        return connection.prepareStatement(sql, new String[]{table.autoIncrement});
    }

    private void captureGeneratedKey(PreparedStatement ps) throws SQLException {
        if (type.equals("sqlite")) {
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                if (rs.next()) lastInsertId = rs.getLong(1);
            }
            return;
        }
        if (type.equals("mysql")) {
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT LAST_INSERT_ID()")) {
                if (rs.next()) lastInsertId = rs.getLong(1);
            }
            return;
        }
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) {
                Object key = keys.getObject(1);
                if (key instanceof Number n) lastInsertId = n.longValue();
            }
        }
    }

    private static void bind(PreparedStatement ps, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            ps.setObject(i + 1, value);
        }
    }

    private void ensureConnected() throws SQLException {
        if (!enabled) throw new SQLException("Database is not connected");
    }

    private static String urlEncode(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String percentDecode(String s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); ) {
            char c = s.charAt(i);
            if (c == '%' && i + 2 < s.length()) {
                try {
                    out.write(Integer.parseInt(s.substring(i + 1, i + 3), 16));
                    i += 3;
                    continue;
                } catch (NumberFormatException ignored) {}
            }
            byte[] bytes = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
            out.write(bytes, 0, bytes.length);
            i++;
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
