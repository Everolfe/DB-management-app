package com.github.everolfe.util;

import com.github.everolfe.config.DatabaseConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnector {
    private static Connection connection = null;
    private static DatabaseConfig currentConfig = null;
    private static long lastConnectionCheck = 0;
    private static final long CONNECTION_CHECK_INTERVAL = 5000; // 5 секунд
    private static final Object lock = new Object(); // Добавлено: объект для синхронизации

    static {
        try {
            Class.forName("org.postgresql.Driver");
            System.out.println("PostgreSQL driver loaded");
        } catch (ClassNotFoundException e) {
            System.err.println("PostgreSQL driver not found!");
        }
    }

    public static boolean connect(DatabaseConfig config) {
        synchronized (lock) {
            try {
                if (connection != null && !connection.isClosed()) {
                    connection.close();
                }

                connection = DriverManager.getConnection(
                        config.getUrl(),
                        config.getUsername(),
                        config.getPassword()
                );

                // Важно: отключаем auto-commit для длительных операций
                connection.setAutoCommit(true);
                // Увеличиваем время ожидания для больших операций
                Statement stmt = connection.createStatement();
                stmt.execute("SET statement_timeout = 300000"); // 5 минут
                stmt.execute("SET lock_timeout = 60000"); // 1 минута
                stmt.close();

                currentConfig = config;
                lastConnectionCheck = System.currentTimeMillis();
                System.out.println("Connected to: " + config.getDatabase());
                return true;

            } catch (SQLException e) {
                System.err.println("Connection error: " + e.getMessage());
                connection = null;
                currentConfig = null;
                return false;
            }
        }
    }

    public static Connection getConnection() throws SQLException {
        synchronized (lock) {
            if (connection == null || connection.isClosed()) {
                // Попытка переподключения
                if (currentConfig != null) {
                    System.out.println("Attempting to reconnect...");
                    if (reconnect()) {
                        return connection;
                    }
                }
                throw new SQLException("No active connection. Call connect() first.");
            }
            return connection;
        }
    }

    public static void testConnection(DatabaseConfig config) throws SQLException {
        try (Connection testConn = DriverManager.getConnection(
                config.getUrl(),
                config.getUsername(),
                config.getPassword())) {
            System.out.println("Test connection successful to: " + config.getDatabase());
        }
    }

    public static void disconnect() {
        synchronized (lock) {
            try {
                if (connection != null && !connection.isClosed()) {
                    connection.close();
                    System.out.println("Disconnected from database");
                }
            } catch (SQLException e) {
                System.err.println("Error disconnecting: " + e.getMessage());
            } finally {
                connection = null;
                currentConfig = null;
            }
        }
    }

    public static boolean isConnected() {
        synchronized (lock) {
            try {
                return connection != null && !connection.isClosed();
            } catch (SQLException e) {
                return false;
            }
        }
    }

    public static boolean isConnectionValid() {
        synchronized (lock) {
            if (!isConnected()) {
                return false;
            }

            // Проверяем не чаще чем раз в 5 секунд
            long now = System.currentTimeMillis();
            if (now - lastConnectionCheck < CONNECTION_CHECK_INTERVAL) {
                return true;
            }

            try {
                // Пытаемся выполнить простой запрос
                try (Statement stmt = connection.createStatement()) {
                    stmt.executeQuery("SELECT 1").close();
                }
                lastConnectionCheck = now;
                return true;
            } catch (SQLException e) {
                System.err.println("Connection validation failed: " + e.getMessage());
                disconnect();
                return false;
            }
        }
    }

    public static DatabaseConfig getCurrentConfig() {
        synchronized (lock) {
            return currentConfig;
        }
    }

    public static boolean reconnect() {
        synchronized (lock) {
            if (currentConfig == null) {
                return false;
            }

            try {
                if (connection != null && !connection.isClosed()) {
                    connection.close();
                }

                connection = DriverManager.getConnection(
                        currentConfig.getUrl(),
                        currentConfig.getUsername(),
                        currentConfig.getPassword()
                );

                // Настройка параметров
                connection.setAutoCommit(true);
                Statement stmt = connection.createStatement();
                stmt.execute("SET statement_timeout = 300000");
                stmt.execute("SET lock_timeout = 60000");
                stmt.close();

                lastConnectionCheck = System.currentTimeMillis();
                System.out.println("Reconnected to database");
                return true;
            } catch (Exception e) {
                System.err.println("Reconnection failed: " + e.getMessage());
                connection = null;
                return false;
            }
        }
    }

    // Новый метод: принудительное обновление соединения
    public static void refreshConnection() throws SQLException {
        synchronized (lock) {
            if (connection != null && !connection.isClosed()) {
                // Пытаемся "разбудить" соединение
                try (Statement stmt = connection.createStatement()) {
                    stmt.execute("SELECT 1");
                } catch (SQLException e) {
                    // Если соединение мертво, переподключаемся
                    if (currentConfig != null) {
                        reconnect();
                    } else {
                        throw new SQLException("Cannot refresh: no connection config available");
                    }
                }
            }
        }
    }
}