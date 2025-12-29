// ConnectionManager.java
package com.github.everolfe.util;

import com.github.everolfe.config.DatabaseConfig;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import java.util.Optional;

public class ConnectionManager {
    private static ConnectionManager instance;
    private DatabaseConfig currentConfig;

    private ConnectionManager() {}

    public static ConnectionManager getInstance() {
        if (instance == null) {
            instance = new ConnectionManager();
        }
        return instance;
    }

    public boolean ensureConnection() {
        // Проверяем, есть ли активное и валидное соединение
        if (DatabaseConnector.isConnectionValid()) {
            return true;
        }

        // Если соединение потеряно, пытаемся переподключиться
        if (currentConfig != null) {
            System.out.println("Connection lost, attempting to reconnect...");
            if (DatabaseConnector.reconnect()) {
                System.out.println("Reconnected successfully");
                return true;
            }
        }

        return false;
    }

    public boolean reconnect(DatabaseConfig config) {
        try {
            DatabaseConnector.disconnect();
            boolean connected = DatabaseConnector.connect(config);
            if (connected) {
                currentConfig = config;
                return true;
            }
        } catch (Exception e) {
            System.err.println("Reconnection failed: " + e.getMessage());
        }
        return false;
    }

    public void setConfig(DatabaseConfig config) {
        this.currentConfig = config;
    }

    public DatabaseConfig getConfig() {
        return currentConfig;
    }

    public boolean showReconnectDialog() {
        if (currentConfig == null) {
            return false;
        }

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Соединение потеряно");
        alert.setHeaderText("Соединение с базой данных потеряно");
        alert.setContentText("Хотите попробовать переподключиться?\n\n" +
                "Текущие настройки:\n" +
                "Хост: " + currentConfig.getHost() + ":" + currentConfig.getPort() + "\n" +
                "База: " + currentConfig.getDatabase() + "\n" +
                "Пользователь: " + currentConfig.getUsername());

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            return DatabaseConnector.reconnect();
        }

        return false;
    }

    public static void showConnectionError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка соединения");
        alert.setHeaderText("Не удалось подключиться к базе данных");
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static void showConnectionWarning(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Предупреждение");
        alert.setHeaderText("Проблемы с соединением");
        alert.setContentText(message);
        alert.showAndWait();
    }
}