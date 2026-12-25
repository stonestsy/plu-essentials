package com.plu.plugin.storage;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** MongoDB / Redis 的行存储抽象，由 DatabaseManager 把 SQL 子集映射到这些操作。 */
interface NoSqlStore {

    List<Object[]> select(StorageSchema.Table table, List<String> columns, Map<String, Object> where,
                          String orderBy, boolean desc, Integer limit) throws SQLException;

    /**
     * @param onDuplicate 目标列 -> 来源列；为空表示普通 INSERT
     * @return 影响行数（INSERT IGNORE 冲突时返回 0）
     */
    int insert(StorageSchema.Table table, Map<String, Object> row, boolean ignore,
               Map<String, String> onDuplicate) throws SQLException;

    int update(StorageSchema.Table table, Map<String, Object> set, Map<String, Object> where) throws SQLException;

    int delete(StorageSchema.Table table, Map<String, Object> where) throws SQLException;

    long getLastInsertId();

    void close();
}
