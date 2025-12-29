package com.github.everolfe.dao;

import com.github.everolfe.model.TableInfo;
import com.github.everolfe.model.ColumnInfo;
import com.github.everolfe.util.DatabaseConnector;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class TableDAO {

    /**
     * Получает список всех таблиц в базе данных
     */
    public List<TableInfo> getAllTables() throws SQLException {
        checkConnection();
        List<TableInfo> tables = new ArrayList<>();
        Connection conn = DatabaseConnector.getConnection();

        String sql = """
            SELECT table_schema, table_name
            FROM information_schema.tables
            WHERE table_schema NOT IN ('pg_catalog', 'information_schema')
            AND table_type = 'BASE TABLE'
            ORDER BY table_schema, table_name
            """;

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                TableInfo table = new TableInfo();
                table.setSchema(rs.getString("table_schema"));
                table.setName(rs.getString("table_name"));

                // Получаем количество строк
                table.setRowCount(getRowCount(table));

                // Получаем информацию о колонках
                table.setColumns(getTableColumns(table));

                tables.add(table);
            }
        }

        return tables;
    }

    /**
     * Получает информацию о колонках таблицы
     */
    public List<ColumnInfo> getTableColumns(TableInfo table) throws SQLException {
        List<ColumnInfo> columns = new ArrayList<>();
        Connection conn = DatabaseConnector.getConnection();

        String sql = """
            SELECT 
                column_name,
                data_type,
                character_maximum_length as size,
                is_nullable,
                column_default
            FROM information_schema.columns
            WHERE table_schema = ? AND table_name = ?
            ORDER BY ordinal_position
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, table.getSchema());
            pstmt.setString(2, table.getName());

            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                ColumnInfo column = new ColumnInfo();
                column.setName(rs.getString("column_name"));
                column.setType(rs.getString("data_type"));

                int size = rs.getInt("size");
                if (!rs.wasNull()) {
                    column.setSize(size);
                }

                column.setNullable("YES".equals(rs.getString("is_nullable")));
                column.setDefaultValue(rs.getString("column_default"));

                // Проверяем, является ли колонка первичным ключом
                column.setPrimaryKey(isPrimaryKey(table, column.getName()));

                columns.add(column);
            }
        }

        return columns;
    }

    /**
     * Создает новую таблицу
     */
    public void createTable(TableInfo table) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();

        StringBuilder sql = new StringBuilder();
        sql.append("CREATE TABLE ").append(table.getFullName()).append(" (");

        List<String> columnDefinitions = new ArrayList<>();
        List<String> primaryKeys = new ArrayList<>();

        for (ColumnInfo column : table.getColumns()) {
            columnDefinitions.add(column.getDefinition());
            if (column.isPrimaryKey()) {
                primaryKeys.add(column.getName());
            }
        }

        // Если есть составной первичный ключ
        if (!primaryKeys.isEmpty() && primaryKeys.size() > 1) {
            columnDefinitions.add("PRIMARY KEY (" + String.join(", ", primaryKeys) + ")");
        }

        sql.append(String.join(", ", columnDefinitions));
        sql.append(")");

        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql.toString());
        }
    }

    /**
     * Удаляет таблицу
     */
    public void dropTable(String schema, String tableName) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();
        String sql = "DROP TABLE " + schema + "." + tableName + " CASCADE";

        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }

    /**
     * Добавляет колонку в таблицу
     */
    public void addColumn(String schema, String tableName, ColumnInfo column) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();
        String sql = String.format("ALTER TABLE %s.%s ADD COLUMN %s",
                schema, tableName, column.getDefinition());

        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }

    /**
     * Удаляет колонку из таблицы
     */
    public void dropColumn(String schema, String tableName, String columnName) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();
        String sql = String.format("ALTER TABLE %s.%s DROP COLUMN %s",
                schema, tableName, columnName);

        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }

    /**
     * Получает количество строк в таблице
     */
    private long getRowCount(TableInfo table) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();
        String sql = "SELECT COUNT(*) FROM " + table.getFullName();

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        }
        return 0;
    }

    /**
     * Проверяет, является ли колонка первичным ключом
     */
    private boolean isPrimaryKey(TableInfo table, String columnName) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();

        String sql = """
            SELECT 1
            FROM information_schema.key_column_usage
            WHERE table_schema = ? 
              AND table_name = ? 
              AND column_name = ?
              AND constraint_name LIKE '%pkey%'
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, table.getSchema());
            pstmt.setString(2, table.getName());
            pstmt.setString(3, columnName);

            ResultSet rs = pstmt.executeQuery();
            return rs.next();
        }
    }

    /**
     * Получает данные таблицы
     */
    public ResultSet getTableData(String schema, String tableName, int limit, int offset) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();
        String sql = String.format("SELECT * FROM %s.%s LIMIT ? OFFSET ?", schema, tableName);

        PreparedStatement pstmt = conn.prepareStatement(sql);
        pstmt.setInt(1, limit);
        pstmt.setInt(2, offset);

        return pstmt.executeQuery();
    }

    private void checkConnection() throws SQLException {
        if (!DatabaseConnector.isConnected()) {
            throw new SQLException("No active database connection. Please connect first.");
        }
    }
    public int insertRow(String schema, String tableName, Map<String, Object> data) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();

        // Получаем информацию о типах столбцов таблицы
        Map<String, String> columnTypes = getColumnTypes(conn, schema, tableName);

        List<String> columns = new ArrayList<>();
        List<Object> values = new ArrayList<>();
        List<String> placeholders = new ArrayList<>();

        for (Map.Entry<String, Object> entry : data.entrySet()) {
            if (entry.getValue() != null) {
                columns.add(entry.getKey());

                // Преобразуем значение в соответствии с типом столбца
                String columnType = columnTypes.get(entry.getKey());
                Object convertedValue = convertValueForColumn(entry.getValue(), columnType);

                values.add(convertedValue);
                placeholders.add("?");
            }
        }

        String sql = String.format("INSERT INTO %s.%s (%s) VALUES (%s)",
                escapeIdentifier(schema), escapeIdentifier(tableName),
                columns.stream().map(this::escapeIdentifier).collect(Collectors.joining(", ")),
                String.join(", ", placeholders));

        try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.size(); i++) {
                Object value = values.get(i);
                String columnName = columns.get(i);
                String columnType = columnTypes.get(columnName);

                setPreparedStatementValue(pstmt, i + 1, value, columnType);
            }

            int affectedRows = pstmt.executeUpdate();

            try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getInt(1);
                }
            }

            return affectedRows;
        }
    }

    // Метод для получения типов столбцов
    private Map<String, String> getColumnTypes(Connection conn, String schema, String tableName) throws SQLException {
        Map<String, String> columnTypes = new HashMap<>();

        String sql = """
        SELECT column_name, data_type 
        FROM information_schema.columns 
        WHERE table_schema = ? AND table_name = ?
        """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, schema);
            pstmt.setString(2, tableName);

            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    columnTypes.put(rs.getString("column_name"), rs.getString("data_type"));
                }
            }
        }

        return columnTypes;
    }

    // Метод для преобразования значений
    private Object convertValueForColumn(Object value, String columnType) {
        if (value == null) return null;

        String stringValue = String.valueOf(value);

        if (columnType != null) {
            columnType = columnType.toUpperCase();

            if (columnType.contains("DATE") || columnType.contains("TIMESTAMP")) {
                try {
                    // Пробуем разные форматы дат
                    return LocalDate.parse(stringValue);
                } catch (Exception e1) {
                    try {
                        return LocalDateTime.parse(stringValue);
                    } catch (Exception e2) {
                        return value; // Оставляем как есть, если не распарсилось
                    }
                }
            } else if (columnType.contains("INT") || columnType.contains("NUMERIC") || columnType.contains("DECIMAL")) {
                try {
                    if (stringValue.contains(".")) {
                        return Double.parseDouble(stringValue);
                    } else {
                        return Long.parseLong(stringValue);
                    }
                } catch (NumberFormatException e) {
                    return value;
                }
            } else if (columnType.contains("BOOL")) {
                String lower = stringValue.toLowerCase();
                if (lower.equals("true") || lower.equals("1") || lower.equals("t")) {
                    return true;
                } else if (lower.equals("false") || lower.equals("0") || lower.equals("f")) {
                    return false;
                }
            }
        }

        return value; // По умолчанию оставляем как есть
    }

    // Метод для установки значения в PreparedStatement с правильным типом
    private void setPreparedStatementValue(PreparedStatement pstmt, int index, Object value, String columnType)
            throws SQLException {

        if (value == null) {
            pstmt.setNull(index, java.sql.Types.NULL);
            return;
        }

        if (columnType != null) {
            columnType = columnType.toUpperCase();

            if (value instanceof LocalDate && columnType.contains("DATE")) {
                pstmt.setDate(index, java.sql.Date.valueOf((LocalDate) value));
                return;
            } else if (value instanceof LocalDateTime && columnType.contains("TIMESTAMP")) {
                pstmt.setTimestamp(index, java.sql.Timestamp.valueOf((LocalDateTime) value));
                return;
            }
        }

        // Автоопределение по типу объекта
        if (value instanceof Date date) {
            pstmt.setDate(index, new java.sql.Date(date.getTime()));
        } else if (value instanceof LocalDate localDate) {
            pstmt.setDate(index, java.sql.Date.valueOf(localDate));
        } else if (value instanceof LocalDateTime localDateTime) {
            pstmt.setTimestamp(index, java.sql.Timestamp.valueOf(localDateTime));
        } else if (value instanceof Integer) {
            pstmt.setInt(index, (Integer) value);
        } else if (value instanceof Long) {
            pstmt.setLong(index, (Long) value);
        } else if (value instanceof Double) {
            pstmt.setDouble(index, (Double) value);
        } else if (value instanceof Boolean) {
            pstmt.setBoolean(index, (Boolean) value);
        } else {
            pstmt.setString(index, String.valueOf(value));
        }
    }

    private String escapeIdentifier(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
    public int updateRow(String schema, String tableName,
                         Map<String, Object> data,
                         Map<String, Object> whereConditions) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();

        List<String> setClauses = new ArrayList<>();
        List<Object> setValues = new ArrayList<>();

        for (Map.Entry<String, Object> entry : data.entrySet()) {
            setClauses.add(entry.getKey() + " = ?");
            setValues.add(entry.getValue());
        }

        List<String> whereClauses = new ArrayList<>();
        List<Object> whereValues = new ArrayList<>();

        for (Map.Entry<String, Object> entry : whereConditions.entrySet()) {
            whereClauses.add(entry.getKey() + " = ?");
            whereValues.add(entry.getValue());
        }

        String sql = String.format("UPDATE %s.%s SET %s WHERE %s",
                schema, tableName,
                String.join(", ", setClauses),
                String.join(" AND ", whereClauses));

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            int paramIndex = 1;

            // SET значения
            for (Object value : setValues) {
                pstmt.setObject(paramIndex++, value);
            }

            // WHERE значения
            for (Object value : whereValues) {
                pstmt.setObject(paramIndex++, value);
            }

            return pstmt.executeUpdate();
        }
    }

    /**
     * Удаляет строку из таблицы
     */
    public int deleteRow(String schema, String tableName,
                         Map<String, Object> whereConditions) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();

        List<String> whereClauses = new ArrayList<>();
        List<Object> whereValues = new ArrayList<>();

        for (Map.Entry<String, Object> entry : whereConditions.entrySet()) {
            whereClauses.add(entry.getKey() + " = ?");
            whereValues.add(entry.getValue());
        }

        String sql = String.format("DELETE FROM %s.%s WHERE %s",
                schema, tableName,
                String.join(" AND ", whereClauses));

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < whereValues.size(); i++) {
                pstmt.setObject(i + 1, whereValues.get(i));
            }

            return pstmt.executeUpdate();
        }
    }

    public void renameColumn(String schema, String tableName,
                             String oldColumnName, String newColumnName) throws SQLException {
        Connection conn = DatabaseConnector.getConnection();
        String sql = String.format("ALTER TABLE %s.%s RENAME COLUMN %s TO %s",
                schema, tableName, oldColumnName, newColumnName);

        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }
    /**
     * Получает информацию о первичном ключе таблицы
     */
    public List<String> getPrimaryKeys(String schema, String tableName) throws SQLException {
        List<String> primaryKeys = new ArrayList<>();
        Connection conn = DatabaseConnector.getConnection();

        // Попробуем несколько способов определения первичных ключей
        String sql = """
        SELECT kcu.column_name
        FROM information_schema.table_constraints tc
        JOIN information_schema.key_column_usage kcu
          ON tc.constraint_name = kcu.constraint_name
         AND tc.table_schema = kcu.table_schema
         AND tc.table_name = kcu.table_name
        WHERE tc.table_schema = ?
          AND tc.table_name = ?
          AND tc.constraint_type = 'PRIMARY KEY'
        ORDER BY kcu.ordinal_position
        """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, schema);
            pstmt.setString(2, tableName);

            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                primaryKeys.add(rs.getString("column_name"));
            }
        }

        // Если не нашли через information_schema, пробуем другой способ
        if (primaryKeys.isEmpty()) {
            System.out.println("Первый запрос не нашел PK, пробуем альтернативный метод...");

            // Альтернативный запрос для PostgreSQL
            String altSql = """
            SELECT a.attname AS column_name
            FROM pg_index i
            JOIN pg_attribute a ON a.attrelid = i.indrelid 
                               AND a.attnum = ANY(i.indkey)
            WHERE i.indrelid = ?::regclass
              AND i.indisprimary
            ORDER BY a.attnum
            """;

            try (PreparedStatement pstmt = conn.prepareStatement(altSql)) {
                pstmt.setString(1, schema + "." + tableName);
                ResultSet rs = pstmt.executeQuery();
                while (rs.next()) {
                    primaryKeys.add(rs.getString("column_name"));
                }
            } catch (SQLException e) {
                System.out.println("Альтернативный запрос тоже не сработал: " + e.getMessage());
            }
        }

        // Если все еще пусто, ищем через DatabaseMetaData
        if (primaryKeys.isEmpty()) {
            System.out.println("Пробуем DatabaseMetaData...");
            DatabaseMetaData metaData = conn.getMetaData();
            ResultSet rs = metaData.getPrimaryKeys(null, schema, tableName);
            while (rs.next()) {
                primaryKeys.add(rs.getString("COLUMN_NAME"));
            }
            rs.close();
        }

        System.out.println("Найдены первичные ключи для " + schema + "." + tableName + ": " + primaryKeys);
        return primaryKeys;
    }
}