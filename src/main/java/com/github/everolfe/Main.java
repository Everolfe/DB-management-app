package com.github.everolfe;

import com.github.everolfe.config.DatabaseConfig;
import com.github.everolfe.config.ConfigManager;
import com.github.everolfe.util.ConnectionManager;
import com.github.everolfe.util.DatabaseConnector;
import com.github.everolfe.controller.TableManagerController;
import com.github.everolfe.controller.QueryManagerController;
import com.github.everolfe.controller.BackupManagerController;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public class Main extends Application {

    private DatabaseConfig currentConfig;
    private TabPane tabPane;
    private ProgressIndicator progressIndicator;
    private VBox loadingScreen;

    @Override
    public void start(Stage primaryStage) {
        System.out.println("=== Database Management System ===");
        System.out.println("Config file: " + ConfigManager.getConfigFilePath());

        // Создаем экран загрузки
        createLoadingScreen(primaryStage);

        // Загружаем конфигурацию и пытаемся подключиться автоматически
        autoConnect(primaryStage);
    }

    private void createLoadingScreen(Stage stage) {
        stage.setTitle("Database Management System - Loading...");

        loadingScreen = new VBox(20);
        loadingScreen.setPadding(new Insets(30));
        loadingScreen.setAlignment(Pos.CENTER);
        loadingScreen.setStyle("-fx-background-color: #f5f5f5;");

        Label loadingLabel = new Label("Подключение к базе данных...");
        loadingLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        progressIndicator = new ProgressIndicator();
        progressIndicator.setPrefSize(50, 50);

        loadingScreen.getChildren().addAll(loadingLabel, progressIndicator);

        Scene scene = new Scene(loadingScreen, 400, 300);
        stage.setScene(scene);
        stage.show();
    }

    private void autoConnect(Stage stage) {
        // Загружаем конфигурацию
        currentConfig = ConfigManager.loadConfig();
        System.out.println("Auto-connecting to database: " + currentConfig.getDatabase());

        // Обновляем текст загрузки
        Platform.runLater(() -> {
            Label loadingLabel = (Label) loadingScreen.getChildren().get(0);
            loadingLabel.setText("Подключение к " + currentConfig.getDatabase() + "...");
        });

        // Подключаемся в отдельном потоке
        new Thread(() -> {
            boolean connected = false;
            Exception connectionError = null;

            try {
                // Пытаемся подключиться
                connected = DatabaseConnector.connect(currentConfig);

                if (!connected) {
                    connectionError = new Exception("Не удалось установить соединение с базой данных");
                }
            } catch (Exception e) {
                connected = false;
                connectionError = e;
            }

            final boolean finalConnected = connected;
            final Exception finalError = connectionError;

            Platform.runLater(() -> {
                if (finalConnected) {
                    // Успешное подключение
                    System.out.println("Successfully connected to database");
                    showMainWindow(stage);
                } else {
                    // Ошибка подключения
                    System.err.println("Connection failed: " + (finalError != null ? finalError.getMessage() : "Unknown error"));
                    showConnectionError(stage, finalError);
                }
            });
        }).start();
    }

    private void showConnectionError(Stage stage, Exception error) {
        VBox errorScreen = new VBox(20);
        errorScreen.setPadding(new Insets(30));
        errorScreen.setAlignment(Pos.CENTER);
        errorScreen.setStyle("-fx-background-color: #fff0f0;");

        Label errorIcon = new Label("❌");
        errorIcon.setStyle("-fx-font-size: 48px;");

        Label errorTitle = new Label("Ошибка подключения");
        errorTitle.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #d32f2f;");

        TextArea errorDetails = new TextArea();
        errorDetails.setText("Не удалось подключиться к базе данных.\n\n" +
                "База данных: " + currentConfig.getDatabase() + "\n" +
                "Хост: " + currentConfig.getHost() + ":" + currentConfig.getPort() + "\n" +
                "Пользователь: " + currentConfig.getUsername() + "\n\n" +
                "Ошибка: " + (error != null ? error.getMessage() : "Неизвестная ошибка"));
        errorDetails.setEditable(false);
        errorDetails.setWrapText(true);
        errorDetails.setPrefSize(350, 150);
        errorDetails.setStyle("-fx-font-family: monospace; -fx-font-size: 12px;");

        HBox buttonBox = new HBox(15);
        buttonBox.setAlignment(Pos.CENTER);

        Button retryButton = new Button("Повторить попытку");
        retryButton.setStyle("-fx-font-size: 14px; -fx-padding: 8 20 8 20;");
        retryButton.setOnAction(e -> {
            // Возвращаемся к экрану загрузки и пробуем снова
            createLoadingScreen(stage);
            autoConnect(stage);
        });

        Button exitButton = new Button("Выход");
        exitButton.setStyle("-fx-font-size: 14px; -fx-padding: 8 20 8 20; -fx-background-color: #ffcdd2;");
        exitButton.setOnAction(e -> stage.close());

        buttonBox.getChildren().addAll(retryButton, exitButton);

        errorScreen.getChildren().addAll(errorIcon, errorTitle, errorDetails, buttonBox);

        Scene scene = new Scene(errorScreen, 500, 450);
        stage.setScene(scene);
        stage.setTitle("Ошибка подключения - DB Management System");
    }

    private void showMainWindow(Stage stage) {
        stage.setTitle("DB Management System - " + currentConfig.getDatabase());

        // Инициализируем менеджер соединений
        ConnectionManager connectionManager = ConnectionManager.getInstance();
        connectionManager.setConfig(currentConfig);

        tabPane = new TabPane();

        // Создаем все вкладки
        createTabs();

        Scene scene = new Scene(tabPane, 1200, 800);
        stage.setScene(scene);
    }

    private void createTabs() {
        // Вкладка управления таблицами
        Tab tablesTab = new Tab("Таблицы");
        tablesTab.setClosable(false);
        tablesTab.setContent(createTabContentWithConnectionCheck(() -> {
            TableManagerController tableController = new TableManagerController(currentConfig);
            return tableController.createTableManagerUI();
        }));

        // Вкладка SQL запросов
        Tab queriesTab = new Tab("SQL Запросы");
        queriesTab.setClosable(false);
        queriesTab.setContent(createTabContentWithConnectionCheck(() -> {
            QueryManagerController queryController = new QueryManagerController(currentConfig);
            return queryController.createQueryManagerUI();
        }));

        // Вкладка backup
        Tab backupTab = new Tab("Резервное копирование");
        backupTab.setClosable(false);
        backupTab.setContent(createTabContentWithConnectionCheck(() -> {
            BackupManagerController backupController = new BackupManagerController(currentConfig);
            return backupController.createBackupManagerUI();
        }));

        tabPane.getTabs().addAll(tablesTab, queriesTab, backupTab);
    }

    private BorderPane createTabContentWithConnectionCheck(java.util.function.Supplier<BorderPane> contentCreator) {
        BorderPane container = new BorderPane();

        // Сначала проверяем соединение
        ConnectionManager connectionManager = ConnectionManager.getInstance();
        if (!connectionManager.ensureConnection()) {
            // Показываем ошибку соединения
            VBox errorBox = new VBox(20);
            errorBox.setAlignment(Pos.CENTER);
            errorBox.setPadding(new Insets(50));

            Label errorLabel = new Label("⚠️ Нет соединения с базой данных");
            errorLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: red;");

            Label connectionInfo = new Label(
                    "База данных: " + currentConfig.getDatabase() + "\n" +
                            "Хост: " + currentConfig.getHost() + ":" + currentConfig.getPort()
            );
            connectionInfo.setStyle("-fx-font-size: 12px; -fx-text-fill: #666;");
            connectionInfo.setAlignment(Pos.CENTER);

            HBox buttonBox = new HBox(15);
            buttonBox.setAlignment(Pos.CENTER);

            Button reconnectButton = new Button("Переподключиться");
            reconnectButton.setOnAction(e -> {
                if (connectionManager.showReconnectDialog()) {
                    // Если переподключились успешно, загружаем контент
                    container.setCenter(contentCreator.get());
                }
            });

            Button testButton = new Button("Проверить соединение");
            testButton.setOnAction(e -> {
                try {
                    DatabaseConnector.testConnection(currentConfig);
                    showAlert("Успех", "Соединение с базой данных работает нормально!", Alert.AlertType.INFORMATION);
                } catch (Exception ex) {
                    showAlert("Ошибка", "Не удалось подключиться: " + ex.getMessage(), Alert.AlertType.ERROR);
                }
            });

            buttonBox.getChildren().addAll(reconnectButton, testButton);

            errorBox.getChildren().addAll(errorLabel, connectionInfo, buttonBox);
            container.setCenter(errorBox);
        } else {
            // Если соединение есть, загружаем контент
            container.setCenter(contentCreator.get());
        }

        return container;
    }

    private void showAlert(String title, String message, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    @Override
    public void stop() {
        System.out.println("Application closing...");
        DatabaseConnector.disconnect();
    }

    public static void main(String[] args) {
        launch(args);
    }
}