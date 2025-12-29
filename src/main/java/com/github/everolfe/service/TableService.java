package com.github.everolfe.service;

import com.github.everolfe.config.DatabaseConfig;
import com.github.everolfe.dao.TableDAO;
import com.github.everolfe.model.TableInfo;
import com.github.everolfe.model.ColumnInfo;

import com.github.everolfe.util.DatabaseConnector;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TableService {
    private TableDAO tableDAO = new TableDAO();
    private DatabaseConfig config;
    private DatabaseConnector databaseConnector;
    private Connection connection;

    public TableService(DatabaseConfig config) {
        this.config = config;
        this.connection = createConnection();
    }
    private Connection createConnection() {
        try {
            return DriverManager.getConnection(
                    config.getUrl(),
                    config.getUsername(),
                    config.getPassword()
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to create connection: " + e.getMessage(), e);
        }
    }

    public void reconnect() {
        try {
            DatabaseConnector.connect(config);
        } catch (Exception e) {
            throw new RuntimeException("Reconnection failed: " + e.getMessage(), e);
        }
    }
    /**
     * Получает все таблицы
     */
    public List<TableInfo> getAllTables() {
        try {
            if (connection == null || connection.isClosed()) {
                reconnect();
            }
            return tableDAO.getAllTables();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get tables: " + e.getMessage(), e);
        }
    }

    /**
     * Создает новую таблицу
     */
    public void createTable(TableInfo table) {
        try {
            tableDAO.createTable(table);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create table: " + e.getMessage(), e);
        }
    }

    /**
     * Удаляет таблицу
     */
    public void dropTable(String schema, String tableName) {
        try {
            tableDAO.dropTable(schema, tableName);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to drop table: " + e.getMessage(), e);
        }
    }

    /**
     * Добавляет колонку
     */
    public void addColumn(String schema, String tableName, ColumnInfo column) {
        try {
            tableDAO.addColumn(schema, tableName, column);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to add column: " + e.getMessage(), e);
        }
    }

    /**
     * Удаляет колонку
     */
    public void dropColumn(String schema, String tableName, String columnName) {
        try {
            tableDAO.dropColumn(schema, tableName, columnName);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to drop column: " + e.getMessage(), e);
        }
    }

    /**
     * Получает данные таблицы
     */
    public List<Map<String, Object>> getTableData(String schema, String tableName, int limit, int offset) {
        try (ResultSet rs = tableDAO.getTableData(schema, tableName, limit, offset)) {
            return convertResultSetToList(rs);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get table data: " + e.getMessage(), e);
        }
    }

    /**
     * Конвертирует ResultSet в список мап
     */
    private List<Map<String, Object>> convertResultSetToList(ResultSet rs) throws SQLException {
        List<Map<String, Object>> result = new ArrayList<>();
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();

        while (rs.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= columnCount; i++) {
                String columnName = metaData.getColumnName(i);
                Object value = rs.getObject(i);
                row.put(columnName, value);
            }
            result.add(row);
        }

        return result;
    }

    /**
     * Получает имена колонок таблицы
     */
    public List<String> getColumnNames(String schema, String tableName) {
        try {
            TableInfo table = new TableInfo(tableName);
            table.setSchema(schema);
            List<ColumnInfo> columns = tableDAO.getTableColumns(table);

            List<String> columnNames = new ArrayList<>();
            for (ColumnInfo column : columns) {
                columnNames.add(column.getName());
            }
            return columnNames;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get column names: " + e.getMessage(), e);
        }
    }

    public int insertRow(String schema, String tableName, Map<String, Object> data) {
        try {
            return tableDAO.insertRow(schema, tableName, data);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert row: " + e.getMessage(), e);
        }
    }

    /**
     * Обновляет существующую строку
     */
    public int updateRow(String schema, String tableName,
                         Map<String, Object> data,
                         Map<String, Object> whereConditions) {
        try {
            return tableDAO.updateRow(schema, tableName, data, whereConditions);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update row: " + e.getMessage(), e);
        }
    }

    /**
     * Удаляет строку из таблицы
     */
    public int deleteRow(String schema, String tableName,
                         Map<String, Object> whereConditions) {
        try {
            return tableDAO.deleteRow(schema, tableName, whereConditions);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete row: " + e.getMessage(), e);
        }
    }

    /**
     * Получает первичные ключи таблицы
     */
    public List<String> getPrimaryKeys(String schema, String tableName) {
        try {
            return tableDAO.getPrimaryKeys(schema, tableName);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get primary keys: " + e.getMessage(), e);
        }
    }

    /**
     * Получает данные таблицы с возможностью фильтрации
     */
    public List<Map<String, Object>> getTableDataWithFilter(String schema, String tableName,
                                                            String filter, int limit, int offset) {
        try {
            // Здесь можно добавить сложную логику фильтрации
            // Пока просто используем существующий метод
            return getTableData(schema, tableName, limit, offset);
        } catch (Exception e) {
            throw new RuntimeException("Failed to get filtered data: " + e.getMessage(), e);
        }
    }
    public void renameColumn(String schema, String tableName,
                             String oldColumnName, String newColumnName) {
        try {
            tableDAO.renameColumn(schema, tableName, oldColumnName, newColumnName);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to rename column: " + e.getMessage(), e);
        }
    }
}