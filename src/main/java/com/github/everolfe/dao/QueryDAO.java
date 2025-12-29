package com.github.everolfe.dao;

import com.github.everolfe.model.SavedQuery;
import com.github.everolfe.util.DatabaseConnector;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class QueryDAO {

    /**
     * Создает таблицу saved_queries если она не существует
     */
    public void createSavedQueriesTable() throws SQLException {
        checkConnection();
        Connection conn = DatabaseConnector.getConnection();

        String sql = """
            CREATE TABLE IF NOT EXISTS saved_queries (
                id BIGSERIAL PRIMARY KEY,
                name VARCHAR(200) NOT NULL,
                category VARCHAR(100) NOT NULL DEFAULT 'Пользовательский',
                sql_text TEXT NOT NULL,  -- Изменено на sql_text
                description TEXT,
                is_lab_query BOOLEAN NOT NULL DEFAULT FALSE,
                table_name VARCHAR(200),  -- Изменено на table_name
                created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
            """;

        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);

            // Создаем индекс для поиска
            try {
                String indexSql = "CREATE INDEX IF NOT EXISTS idx_saved_queries_name ON saved_queries(name)";
                stmt.executeUpdate(indexSql);

                String indexSql2 = "CREATE INDEX IF NOT EXISTS idx_saved_queries_category ON saved_queries(category)";
                stmt.executeUpdate(indexSql2);
            } catch (SQLException e) {
                // Игнорируем ошибки создания индекса (может уже существовать)
                System.out.println("Indexes already exist or cannot be created: " + e.getMessage());
            }
        }
    }

    /**
     * Получает все сохраненные запросы
     */
    public List<SavedQuery> getAllQueries() throws SQLException {
        checkConnection();
        List<SavedQuery> queries = new ArrayList<>();
        Connection conn = DatabaseConnector.getConnection();

        String sql = "SELECT * FROM saved_queries ORDER BY created_at DESC";

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                queries.add(mapResultSetToQuery(rs));
            }
        }

        return queries;
    }

    /**
     * Получает запросы по категории
     */
    public List<SavedQuery> getQueriesByCategory(String category) throws SQLException {
        checkConnection();
        List<SavedQuery> queries = new ArrayList<>();
        Connection conn = DatabaseConnector.getConnection();

        String sql = "SELECT * FROM saved_queries WHERE category = ? ORDER BY created_at DESC";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, category);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                queries.add(mapResultSetToQuery(rs));
            }
        }

        return queries;
    }

    /**
     * Получает запросы лабораторных работ
     */
    public List<SavedQuery> getLabQueries() throws SQLException {
        checkConnection();
        List<SavedQuery> queries = new ArrayList<>();
        Connection conn = DatabaseConnector.getConnection();

        String sql = "SELECT * FROM saved_queries WHERE is_lab_query = true ORDER BY name";

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                queries.add(mapResultSetToQuery(rs));
            }
        }

        return queries;
    }

    /**
     * Получает запросы по таблице
     */
    public List<SavedQuery> getQueriesByTable(String tableName) throws SQLException {
        checkConnection();
        List<SavedQuery> queries = new ArrayList<>();
        Connection conn = DatabaseConnector.getConnection();

        String sql = "SELECT * FROM saved_queries WHERE table_name = ? ORDER BY created_at DESC";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, tableName);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                queries.add(mapResultSetToQuery(rs));
            }
        }

        return queries;
    }

    /**
     * Сохраняет новый запрос
     */
    public Long saveQuery(SavedQuery query) throws SQLException {
        checkConnection();
        Connection conn = DatabaseConnector.getConnection();

        String sql = """
            INSERT INTO saved_queries 
            (name, category, sql_text, description, is_lab_query, table_name)
            VALUES (?, ?, ?, ?, ?, ?)
            RETURNING id
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, query.getName());
            pstmt.setString(2, query.getCategory());
            pstmt.setString(3, query.getSqlText());
            pstmt.setString(4, query.getDescription());
            pstmt.setBoolean(5, query.isLabQuery());
            pstmt.setString(6, query.getTableName());

            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getLong("id");
            }
        }

        return null;
    }

    /**
     * Обновляет существующий запрос
     */
    public int updateQuery(SavedQuery query) throws SQLException {
        checkConnection();
        Connection conn = DatabaseConnector.getConnection();

        String sql = """
            UPDATE saved_queries 
            SET name = ?, category = ?, sql_text = ?, description = ?, 
                is_lab_query = ?, table_name = ?
            WHERE id = ?
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, query.getName());
            pstmt.setString(2, query.getCategory());
            pstmt.setString(3, query.getSqlText());
            pstmt.setString(4, query.getDescription());
            pstmt.setBoolean(5, query.isLabQuery());
            pstmt.setString(6, query.getTableName());
            pstmt.setLong(7, query.getId());

            return pstmt.executeUpdate();
        }
    }

    /**
     * Удаляет запрос
     */
    public int deleteQuery(Long queryId) throws SQLException {
        checkConnection();
        Connection conn = DatabaseConnector.getConnection();

        String sql = "DELETE FROM saved_queries WHERE id = ?";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, queryId);
            return pstmt.executeUpdate();
        }
    }

    /**
     * Получает запрос по ID
     */
    public SavedQuery getQueryById(Long queryId) throws SQLException {
        checkConnection();
        Connection conn = DatabaseConnector.getConnection();

        String sql = "SELECT * FROM saved_queries WHERE id = ?";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setLong(1, queryId);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                return mapResultSetToQuery(rs);
            }
        }

        return null;
    }

    /**
     * Ищет запросы по тексту
     */
    public List<SavedQuery> searchQueries(String searchText) throws SQLException {
        checkConnection();
        List<SavedQuery> queries = new ArrayList<>();
        Connection conn = DatabaseConnector.getConnection();

        String sql = """
            SELECT * FROM saved_queries 
            WHERE name ILIKE ? 
               OR sql_text ILIKE ? 
               OR description ILIKE ?
            ORDER BY created_at DESC
            """;

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            String pattern = "%" + searchText + "%";
            pstmt.setString(1, pattern);
            pstmt.setString(2, pattern);
            pstmt.setString(3, pattern);

            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                queries.add(mapResultSetToQuery(rs));
            }
        }

        return queries;
    }

    /**
     * Выполняет SQL запрос и возвращает результат
     */
    /**
     * Выполняет SQL запрос и возвращает результат
     */
    public ResultSet executeQuery(String sql) throws SQLException {
        checkConnection();
        Connection conn = DatabaseConnector.getConnection();

        // Улучшенная проверка типа запроса
        String trimmedSql = sql.trim().toUpperCase();

        // Определяем, возвращает ли запрос результаты
        boolean returnsResultSet = trimmedSql.startsWith("SELECT") ||
                trimmedSql.startsWith("WITH") ||
                trimmedSql.startsWith("SHOW") ||
                trimmedSql.startsWith("DESC") ||
                trimmedSql.startsWith("DESCRIBE") ||
                trimmedSql.startsWith("EXPLAIN");

        Statement stmt = conn.createStatement();

        try {
            if (returnsResultSet) {
                return stmt.executeQuery(sql);
            } else {
                // Для не-SELECT запросов
                int affectedRows = stmt.executeUpdate(sql);
                System.out.println("Non-SELECT query executed. Affected rows: " + affectedRows);
                stmt.close();
                return null;
            }
        } catch (SQLException e) {
            stmt.close();
            throw e;
        }
    }

    /**
     * Выполняет запрос с параметрами
     */
    public ResultSet executeQuery(String sql, List<Object> parameters) throws SQLException {
        checkConnection();
        Connection conn = DatabaseConnector.getConnection();

        PreparedStatement pstmt = conn.prepareStatement(sql);

        // Заполняем параметры
        for (int i = 0; i < parameters.size(); i++) {
            pstmt.setObject(i + 1, parameters.get(i));
        }

        return pstmt.executeQuery();
    }

    /**
     * Преобразует ResultSet в SavedQuery
     */
    private SavedQuery mapResultSetToQuery(ResultSet rs) throws SQLException {
        SavedQuery query = new SavedQuery();
        query.setId(rs.getLong("id"));
        query.setName(rs.getString("name"));
        query.setCategory(rs.getString("category"));
        query.setSqlText(rs.getString("sql_text")); // Исправлено на sql_text
        query.setDescription(rs.getString("description"));
        query.setLabQuery(rs.getBoolean("is_lab_query")); // Исправлено на is_lab_query
        query.setTableName(rs.getString("table_name")); // Исправлено на table_name
        query.setCreatedAt(rs.getTimestamp("created_at"));
        return query;
    }

    /**
     * Проверяет существование таблицы saved_queries
     */
    public boolean tableExists() throws SQLException {
        checkConnection();
        Connection conn = DatabaseConnector.getConnection();

        String sql = """
            SELECT EXISTS (
                SELECT FROM information_schema.tables 
                WHERE table_schema = 'public' 
                AND table_name = 'saved_queries'
            )
            """;

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getBoolean(1);
            }
        }
        return false;
    }

    private void checkConnection() throws SQLException {
        if (!DatabaseConnector.isConnected()) {
            throw new SQLException("No active database connection. Please connect first.");
        }
    }
}