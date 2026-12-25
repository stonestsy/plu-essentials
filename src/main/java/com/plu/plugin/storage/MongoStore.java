package com.plu.plugin.storage;

import com.mongodb.MongoBulkWriteException;
import com.mongodb.MongoException;
import com.mongodb.MongoWriteException;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import com.mongodb.client.model.Updates;
import org.bson.BsonNull;
import org.bson.Document;
import org.bson.conversions.Bson;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** MongoDB 行存储：每张表对应一个集合，文档 _id 由主键确定。 */
final class MongoStore implements NoSqlStore {

    private final MongoClient client;
    private final MongoDatabase database;
    private final String prefix;
    private long lastInsertId;

    MongoStore(MongoClient client, MongoDatabase database, String prefix) {
        this.client = client;
        this.database = database;
        this.prefix = prefix;
    }

    private MongoCollection<Document> collection(StorageSchema.Table table) {
        return database.getCollection(table.name);
    }

    @Override
    public List<Object[]> select(StorageSchema.Table table, List<String> columns, Map<String, Object> where,
                                 String orderBy, boolean desc, Integer limit) throws SQLException {
        try {
            if (limit != null && limit <= 0) return new ArrayList<>();
            FindIterable<Document> it = collection(table).find(filter(table, where));
            if (orderBy != null) it = it.sort(desc ? Sorts.descending(orderBy) : Sorts.ascending(orderBy));
            if (limit != null) it = it.limit(limit);
            List<Object[]> rows = new ArrayList<>();
            for (Document doc : it) {
                Object[] row = new Object[columns.size()];
                for (int i = 0; i < columns.size(); i++) {
                    String col = columns.get(i);
                    row[i] = table.convertFromStore(col, doc.get(col));
                }
                rows.add(row);
            }
            return rows;
        } catch (MongoException e) {
            throw new SQLException("MongoDB select failed: " + e.getMessage(), e);
        }
    }

    @Override
    public int insert(StorageSchema.Table table, Map<String, Object> rawRow, boolean ignore,
                      Map<String, String> onDuplicate) throws SQLException {
        try {
            Map<String, Object> row = normalizeRow(table, rawRow);
            if (table.autoIncrement != null && !row.containsKey(table.autoIncrement)) {
                long id = nextSequence(table);
                row.put(table.autoIncrement, (int) id);
                lastInsertId = id;
            }
            Object id = table.pkId(row);
            MongoCollection<Document> coll = collection(table);
            if (onDuplicate.isEmpty()) {
                Document doc = new Document("_id", id);
                for (Map.Entry<String, Object> e : row.entrySet()) doc.put(e.getKey(), mongoValue(e.getValue()));
                try {
                    coll.insertOne(doc);
                    return 1;
                } catch (MongoWriteException | MongoBulkWriteException e) {
                    if (isDuplicateKey(e)) {
                        if (ignore) return 0;
                        throw new SQLException("Duplicate key in " + table.name + ": " + id, e);
                    }
                    throw new SQLException("MongoDB insert failed: " + e.getMessage(), e);
                }
            }
            List<Bson> updates = new ArrayList<>();
            Map<String, Object> setValues = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : onDuplicate.entrySet()) {
                Object value = row.get(e.getValue());
                setValues.put(e.getKey(), value);
                updates.add(Updates.set(e.getKey(), mongoValue(value)));
            }
            for (Map.Entry<String, Object> e : row.entrySet()) {
                if (!setValues.containsKey(e.getKey())) {
                    updates.add(Updates.setOnInsert(e.getKey(), mongoValue(e.getValue())));
                }
            }
            coll.updateOne(Filters.eq("_id", id), Updates.combine(updates), new UpdateOptions().upsert(true));
            return 1;
        } catch (MongoException e) {
            throw new SQLException("MongoDB insert failed: " + e.getMessage(), e);
        }
    }

    @Override
    public int update(StorageSchema.Table table, Map<String, Object> rawSet, Map<String, Object> where) throws SQLException {
        try {
            List<Bson> sets = new ArrayList<>();
            for (Map.Entry<String, Object> e : rawSet.entrySet()) {
                sets.add(Updates.set(e.getKey().toLowerCase(java.util.Locale.ROOT),
                        mongoValue(table.convertForStore(e.getKey(), e.getValue()))));
            }
            if (sets.isEmpty()) return 0;
            long modified = collection(table).updateMany(filter(table, where), Updates.combine(sets)).getModifiedCount();
            return (int) modified;
        } catch (MongoException e) {
            throw new SQLException("MongoDB update failed: " + e.getMessage(), e);
        }
    }

    @Override
    public int delete(StorageSchema.Table table, Map<String, Object> where) throws SQLException {
        try {
            long deleted = collection(table).deleteMany(filter(table, where)).getDeletedCount();
            return (int) deleted;
        } catch (MongoException e) {
            throw new SQLException("MongoDB delete failed: " + e.getMessage(), e);
        }
    }

    @Override
    public long getLastInsertId() {
        return lastInsertId;
    }

    @Override
    public void close() {
        try { client.close(); } catch (Exception ignored) {}
    }

    private long nextSequence(StorageSchema.Table table) {
        MongoCollection<Document> counters = database.getCollection(prefix + "counters");
        Document doc = counters.findOneAndUpdate(Filters.eq("_id", table.suffix), Updates.inc("seq", 1L),
                new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER));
        Object seq = doc == null ? null : doc.get("seq");
        return seq instanceof Number n ? n.longValue() : 1L;
    }

    private Map<String, Object> normalizeRow(StorageSchema.Table table, Map<String, Object> rawRow) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : rawRow.entrySet()) {
            String key = e.getKey().toLowerCase(java.util.Locale.ROOT);
            out.put(key, table.convertForStore(key, e.getValue()));
        }
        return out;
    }

    private Bson filter(StorageSchema.Table table, Map<String, Object> where) {
        if (where == null || where.isEmpty()) return new Document();
        List<Bson> conds = new ArrayList<>();
        for (Map.Entry<String, Object> e : where.entrySet()) {
            String col = e.getKey().toLowerCase(java.util.Locale.ROOT);
            conds.add(Filters.eq(col, table.convertForStore(col, e.getValue())));
        }
        return conds.size() == 1 ? conds.get(0) : Filters.and(conds);
    }

    private static Object mongoValue(Object value) {
        return value == null ? BsonNull.VALUE : value;
    }

    private static boolean isDuplicateKey(MongoException e) {
        if (e instanceof MongoWriteException mwe) return mwe.getError().getCode() == 11000;
        if (e instanceof MongoBulkWriteException mbe) return mbe.getWriteErrors().stream()
                .anyMatch(err -> err.getCode() == 11000);
        return e.getCode() == 11000;
    }
}
