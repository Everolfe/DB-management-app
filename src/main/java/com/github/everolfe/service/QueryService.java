package com.github.everolfe.service;

import com.github.everolfe.config.DatabaseConfig;
import com.github.everolfe.dao.QueryDAO;
import com.github.everolfe.model.SavedQuery;

import com.github.everolfe.util.DatabaseConnector;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

public class QueryService {
    private QueryDAO queryDAO = new QueryDAO();
    private DatabaseConfig config;
    private Connection connection;
    public QueryService(DatabaseConfig config) {
        this.config = config;
        this.connection = createConnection();

    }
    /**
     * Получает все сохраненные запросы
     */
    public List<SavedQuery> getAllQueries() {
        try {
            ensureTableExists();
            return queryDAO.getAllQueries();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get queries: " + e.getMessage(), e);
        }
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
    /**
     * Получает запросы по категории
     */
    public List<SavedQuery> getQueriesByCategory(String category) {
        try {
            ensureTableExists();
            return queryDAO.getQueriesByCategory(category);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get queries by category: " + e.getMessage(), e);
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
     * Получает лабораторные запросы
     */
    public List<SavedQuery> getLabQueries() {
        try {
            ensureTableExists();
            return queryDAO.getLabQueries();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get lab queries: " + e.getMessage(), e);
        }
    }

    /**
     * Получает запросы по таблице
     */
    public List<SavedQuery> getQueriesByTable(String tableName) {
        try {
            ensureTableExists();
            return queryDAO.getQueriesByTable(tableName);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get queries by table: " + e.getMessage(), e);
        }
    }

    /**
     * Сохраняет новый запрос
     */
    public Long saveQuery(SavedQuery query) {
        try {
            ensureTableExists();
            return queryDAO.saveQuery(query);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to save query: " + e.getMessage(), e);
        }
    }

    /**
     * Обновляет существующий запрос
     */
    public int updateQuery(SavedQuery query) {
        try {

            ensureTableExists();
            return queryDAO.updateQuery(query);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update query: " + e.getMessage(), e);
        }
    }

    /**
     * Удаляет запрос
     */
    public int deleteQuery(Long queryId) {
        try {
            ensureTableExists();
            return queryDAO.deleteQuery(queryId);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete query: " + e.getMessage(), e);
        }
    }

    /**
     * Получает запрос по ID
     */
    public SavedQuery getQueryById(Long queryId) {
        try {
            ensureTableExists();
            return queryDAO.getQueryById(queryId);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get query: " + e.getMessage(), e);
        }
    }

    /**
     * Ищет запросы по тексту
     */
    public List<SavedQuery> searchQueries(String searchText) {
        try {
            ensureTableExists();
            return queryDAO.searchQueries(searchText);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to search queries: " + e.getMessage(), e);
        }
    }

    /**
     * Выполняет SQL запрос
     */
    public List<Map<String, Object>> executeQuery(String sql) {
        try {
            ensureTableExists();
            ResultSet rs = queryDAO.executeQuery(sql);
            if (rs == null) {
                // Для не-SELECT запросов возвращаем информацию о выполнении
                List<Map<String, Object>> result = new ArrayList<>();
                Map<String, Object> statusRow = new HashMap<>();
                statusRow.put("Статус", "Успешно");
                statusRow.put("Сообщение", "Команда выполнена");
                statusRow.put("Тип_запроса", "Не-SELECT");
                result.add(statusRow);
                return result;
            }
            return convertResultSetToList(rs);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to execute query: " + e.getMessage(), e);
        }
    }

    /**
     * Выполняет запрос с параметрами
     */
    public List<Map<String, Object>> executeQuery(String sql, List<Object> parameters) {
        try {
            ensureTableExists();
            // Этот метод только для SELECT запросов с параметрами
            ResultSet rs = queryDAO.executeQuery(sql, parameters);
            if (rs == null) {
                return new ArrayList<>();
            }
            return convertResultSetToList(rs);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to execute query: " + e.getMessage(), e);
        }
    }

    /**
     * Конвертирует ResultSet в список
     */
    private List<Map<String, Object>> convertResultSetToList(ResultSet rs) throws SQLException {
        List<Map<String, Object>> result = new ArrayList<>();
        java.sql.ResultSetMetaData metaData = rs.getMetaData();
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
     * Создает начальные лабораторные запросы (5-6 лабораторная)
     */
    public void createLabQueries() {
        try {
            ensureTableExists();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to create table: " + e.getMessage(), e);
        }

        // Проверяем, есть ли уже лабораторные запросы
        try {
            List<SavedQuery> existingLabQueries = queryDAO.getLabQueries();
            if (!existingLabQueries.isEmpty()) {
                System.out.println("Lab queries already exist. Skipping creation.");
                return;
            }
        } catch (SQLException e) {
            System.err.println("Error checking existing lab queries: " + e.getMessage());
        }

        List<SavedQuery> labQueries = new ArrayList<>();

        // Лабораторная 5 - Базовые запросы
        labQueries.add(createLabQuery(
                "5.1 - Выборка всех таблиц",
                """
                SELECT 
                    table_schema,
                    table_name,
                    table_type
                FROM information_schema.tables
                WHERE table_schema NOT IN ('pg_catalog', 'information_schema')
                ORDER BY table_schema, table_name
                """,
                "Выборка всех пользовательских таблиц",
                "information_schema.tables"
        ));

        labQueries.add(createLabQuery(
                "5.2 - Выборка колонок таблицы",
                """
                SELECT 
                    table_name,
                    column_name,
                    data_type,
                    is_nullable,
                    character_maximum_length
                FROM information_schema.columns
                WHERE table_schema = 'public'
                ORDER BY table_name, ordinal_position
                """,
                "Получение информации о колонках таблиц",
                "information_schema.columns"
        ));

        labQueries.add(createLabQuery(
                "5.3 - JOIN таблиц и колонок",
                """
                SELECT 
                    t.table_name,
                    c.column_name,
                    c.data_type,
                    c.is_nullable
                FROM information_schema.tables t
                JOIN information_schema.columns c 
                    ON t.table_schema = c.table_schema 
                    AND t.table_name = c.table_name
                WHERE t.table_schema = 'public'
                ORDER BY t.table_name, c.ordinal_position
                """,
                "JOIN таблиц с их колонками",
                "information_schema.tables, information_schema.columns"
        ));

        // Лабораторная 6 - Расширенные запросы
        labQueries.add(createLabQuery(
                "6.1 - Агрегатные функции",
                """
                SELECT 
                    table_name,
                    COUNT(*) as column_count,
                    SUM(CASE WHEN is_nullable = 'YES' THEN 1 ELSE 0 END) as nullable_count,
                    SUM(CASE WHEN data_type LIKE '%int%' THEN 1 ELSE 0 END) as integer_columns
                FROM information_schema.columns
                WHERE table_schema = 'public'
                GROUP BY table_name
                ORDER BY column_count DESC
                """,
                "Статистика по колонкам таблиц",
                "information_schema.columns"
        ));

        labQueries.add(createLabQuery(
                "6.2 - Подзапросы",
                """
                SELECT 
                    table_name,
                    (SELECT COUNT(*) 
                     FROM information_schema.columns c2 
                     WHERE c2.table_name = c1.table_name 
                       AND c2.table_schema = c1.table_schema) as column_count
                FROM information_schema.columns c1
                WHERE table_schema = 'public'
                GROUP BY table_schema, table_name
                HAVING (SELECT COUNT(*) 
                        FROM information_schema.columns c2 
                        WHERE c2.table_name = c1.table_name 
                          AND c2.table_schema = c1.table_schema) > 2
                ORDER BY column_count DESC
                """,
                "Использование подзапросов",
                "information_schema.columns"
        ));

        // Сохраняем лабораторные запросы
        int savedCount = 0;
        for (SavedQuery query : labQueries) {
            try {
                queryDAO.saveQuery(query);
                savedCount++;
                System.out.println("Saved lab query: " + query.getName());
            } catch (SQLException e) {
                System.err.println("Error saving lab query '" + query.getName() + "': " + e.getMessage());
            }
        }

        System.out.println("Created " + savedCount + " lab queries");
    }

    /**
     * Создает лабораторный запрос
     */
    private SavedQuery createLabQuery(String name, String sql, String description, String tableName) {
        SavedQuery query = new SavedQuery(name, sql);
        query.setDescription(description);
        query.setCategory("Лабораторная работа");
        query.setLabQuery(true);
        query.setTableName(tableName);
        return query;
    }

    /**
     * Проверяет существование таблицы и создает если нужно
     */
    private void ensureTableExists() throws SQLException {
        if (!queryDAO.tableExists()) {
            System.out.println("Table 'saved_queries' does not exist. Creating...");
            queryDAO.createSavedQueriesTable();
            System.out.println("Table 'saved_queries' created successfully");
        }
    }

    /**
     * Получает статистику по запросам
     */
    public Map<String, Integer> getQueryStatistics() {
        try {
            ensureTableExists();
            List<SavedQuery> queries = queryDAO.getAllQueries();

            Map<String, Integer> stats = new HashMap<>();
            stats.put("Всего запросов", queries.size());

            int labCount = 0;
            int userCount = 0;
            for (SavedQuery query : queries) {
                if (query.isLabQuery()) {
                    labCount++;
                } else {
                    userCount++;
                }
            }

            stats.put("Лабораторных", labCount);
            stats.put("Пользовательских", userCount);

            return stats;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to get statistics: " + e.getMessage(), e);
        }
    }
}