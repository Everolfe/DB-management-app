package com.github.everolfe.controller;

import com.github.everolfe.config.DatabaseConfig;
import com.github.everolfe.model.BackupInfo;
import com.github.everolfe.service.BackupService;
import java.util.List;
import java.util.stream.Collectors;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import java.text.SimpleDateFormat;

public class BackupManagerController {

    private TableView<BackupInfo> backupsTableView;
    private BackupService backupService;
    private ObservableList<BackupInfo> backupsList = FXCollections.observableArrayList();

    public BackupManagerController(DatabaseConfig config) {
        backupService = new BackupService();
    }
    public BorderPane createBackupManagerUI() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        // Верхняя панель с кнопками
        ToolBar toolbar = createToolbar();
        root.setTop(toolbar);

        // Центральная часть со списком бэкапов
        VBox centerPanel = createCenterPanel();
        root.setCenter(centerPanel);

        // Загружаем бэкапы при запуске
        loadBackups();

        return root;
    }

    private ToolBar createToolbar() {
        ToolBar toolbar = new ToolBar();

        Button refreshButton = new Button("🔄 Обновить");
        Button createFullBackupButton = new Button("💾 Создать полный бэкап");
        Button restoreButton = new Button("↩️ Восстановить");
        Button deleteButton = new Button("🗑️ Удалить бэкап");

        refreshButton.setOnAction(e -> loadBackups());
        createFullBackupButton.setOnAction(e -> createFullBackup());
        restoreButton.setOnAction(e -> restoreSelectedBackup());
        deleteButton.setOnAction(e -> deleteSelectedBackup());;

        toolbar.getItems().addAll(
                refreshButton, new Separator(),
                createFullBackupButton, new Separator(),
                restoreButton, deleteButton, new Separator()
        );

        return toolbar;
    }

    private VBox createCenterPanel() {
        VBox panel = new VBox(5);
        panel.setPadding(new Insets(5));

        Label label = new Label("💾 УПРАВЛЕНИЕ БЭКАПАМИ");
        label.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        backupsTableView = new TableView<>();

        TableColumn<BackupInfo, String> nameCol = new TableColumn<>("Имя");
        TableColumn<BackupInfo, String> typeCol = new TableColumn<>("Тип");
        TableColumn<BackupInfo, String> dateCol = new TableColumn<>("Дата создания");
        TableColumn<BackupInfo, String> sizeCol = new TableColumn<>("Размер");
        TableColumn<BackupInfo, String> pathCol = new TableColumn<>("Путь");

        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        nameCol.setPrefWidth(150);

        typeCol.setCellValueFactory(param ->
                new javafx.beans.property.SimpleStringProperty(
                        param.getValue().getType().toString()
                )
        );
        typeCol.setPrefWidth(120);

        dateCol.setCellValueFactory(param -> {
            SimpleDateFormat sdf = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss");
            return new javafx.beans.property.SimpleStringProperty(
                    sdf.format(param.getValue().getCreatedDate())
            );
        });
        dateCol.setPrefWidth(150);

        sizeCol.setCellValueFactory(param ->
                new javafx.beans.property.SimpleStringProperty(
                        param.getValue().getFormattedSize()
                )
        );
        sizeCol.setPrefWidth(100);

        pathCol.setCellValueFactory(param ->
                new javafx.beans.property.SimpleStringProperty(
                        param.getValue().getBackupFile().getPath()
                )
        );
        pathCol.setPrefWidth(300);

        backupsTableView.getColumns().addAll(nameCol, typeCol, dateCol, sizeCol, pathCol);
        backupsTableView.setItems(backupsList);
        backupsTableView.setPrefHeight(400);

        // Двойной клик для восстановления
        backupsTableView.setRowFactory(tv -> {
            TableRow<BackupInfo> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    restoreSelectedBackup();
                }
            });
            return row;
        });

        panel.getChildren().addAll(label, backupsTableView);
        VBox.setVgrow(backupsTableView, Priority.ALWAYS);

        return panel;
    }

    private void loadBackups() {
        try {
            List<BackupInfo> allBackups = backupService.getAvailableBackups();

            // Фильтруем только FULL_DATABASE бэкапы
            List<BackupInfo> fullDatabaseBackups = allBackups.stream()
                    .filter(backup -> backup.getType() == BackupInfo.BackupType.FULL_DATABASE)
                    .collect(Collectors.toList());

            backupsList.setAll(fullDatabaseBackups);

            // Показываем информационное сообщение, если бэкапы не найдены
            if (fullDatabaseBackups.isEmpty()) {
                backupsTableView.setPlaceholder(new Label("Нет полных бэкапов базы данных"));
            }

        } catch (Exception e) {
            showError("Ошибка загрузки", e.getMessage());
        }
    }

    private void createFullBackup() {
        Dialog<BackupInfo> dialog = new Dialog<>();
        dialog.setTitle("Создание полного бэкапа");
        dialog.setHeaderText("Создание полной резервной копии базы данных");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        TextField nameField = new TextField();
        nameField.setPromptText("Имя бэкапа (например: daily_backup)");

        TextArea descriptionArea = new TextArea();
        descriptionArea.setPromptText("Описание бэкапа");
        descriptionArea.setPrefRowCount(3);

        grid.add(new Label("Имя бэкапа:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Описание:"), 0, 1);
        grid.add(descriptionArea, 1, 1);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                if (nameField.getText().trim().isEmpty()) {
                    showWarning("Ошибка", "Имя бэкапа не может быть пустым");
                    return null;
                }

                BackupInfo backup = new BackupInfo();
                backup.setName(nameField.getText().trim());
                backup.setDescription(descriptionArea.getText().trim());
                return backup;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(backupInfo -> {
            // Показываем информационное сообщение о начале
            Alert startingAlert = new Alert(Alert.AlertType.INFORMATION);
            startingAlert.setTitle("Начало создания бэкапа");
            startingAlert.setHeaderText("Начинаем создание бэкапа");
            startingAlert.setContentText("Пожалуйста, подождите. Это может занять несколько минут...");
            startingAlert.show();

            // Создаем задачу для создания бэкапа в фоновом потоке
            Task<BackupInfo> backupTask = new Task<>() {
                @Override
                protected BackupInfo call() throws Exception {
                    try {
                        // Создаем бэкап
                        BackupInfo createdBackup = backupService.createFullBackup(
                                backupInfo.getName(),
                                backupInfo.getDescription()
                        );
                        return createdBackup;
                    } catch (Exception e) {
                        throw new RuntimeException("Ошибка создания бэкапа: " + e.getMessage(), e);
                    }
                }
            };

            // Обработчик успешного завершения
            backupTask.setOnSucceeded(event -> {
                startingAlert.close(); // Закрываем информационное сообщение
                try {
                    BackupInfo createdBackup = backupTask.getValue();
                    showInfo("Успех",
                            "Бэкап успешно создан:\n" +
                                    "Имя: " + createdBackup.getName() + "\n" +
                                    "Размер: " + createdBackup.getFormattedSize() + "\n" +
                                    "Путь: " + createdBackup.getBackupFile().getPath());
                    loadBackups();
                } catch (Exception e) {
                    showError("Ошибка", "Ошибка при обработке результата: " + e.getMessage());
                }
            });

            // Обработчик ошибок
            backupTask.setOnFailed(event -> {
                startingAlert.close(); // Закрываем информационное сообщение
                Throwable exception = backupTask.getException();
                showError("Ошибка создания",
                        "Не удалось создать бэкап:\n" +
                                exception.getMessage());

                // Логируем полную ошибку для отладки
                exception.printStackTrace();
            });

            // Запускаем задачу в отдельном потоке
            Thread backupThread = new Thread(backupTask);
            backupThread.setDaemon(true);
            backupThread.start();
        });
    }

    private void restoreSelectedBackup() {
        BackupInfo selected = backupsTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("Не выбран бэкап", "Выберите бэкап для восстановления");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Подтверждение восстановления");
        confirm.setHeaderText("Восстановление из бэкапа: " + selected.getName());
        confirm.setContentText("ВНИМАНИЕ! Это действие:\n" +
                "1. Может перезаписать существующие данные\n" +
                "2. Может занять несколько минут\n" +
                "3. Не может быть отменено\n\n" +
                "Вы уверены, что хотите продолжить?");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                // Показываем информационное сообщение о начале
                Alert startingAlert = new Alert(Alert.AlertType.INFORMATION);
                startingAlert.setTitle("Восстановление");
                startingAlert.setHeaderText("Начинаем восстановление");
                startingAlert.setContentText("Пожалуйста, подождите. Это может занять несколько минут...");
                startingAlert.show();

                // Создаем задачу для восстановления в фоновом потоке
                Task<Void> restoreTask = new Task<>() {
                    @Override
                    protected Void call() throws Exception {
                        try {
                            backupService.restoreBackup(selected);
                            return null;
                        } catch (Exception e) {
                            throw new RuntimeException("Ошибка восстановления: " + e.getMessage(), e);
                        }
                    }
                };

                // Обработчик успешного завершения
                restoreTask.setOnSucceeded(event -> {
                    startingAlert.close();
                    showInfo("Успех",
                            "База данных успешно восстановлена из бэкапа:\n" +
                                    selected.getName());
                });

                // Обработчик ошибок
                restoreTask.setOnFailed(event -> {
                    startingAlert.close();
                    Throwable exception = restoreTask.getException();
                    showError("Ошибка восстановления", exception.getMessage());
                });

                // Запускаем задачу в отдельном потоке
                Thread restoreThread = new Thread(restoreTask);
                restoreThread.setDaemon(true);
                restoreThread.start();
            }
        });
    }

    private void deleteSelectedBackup() {
        BackupInfo selected = backupsTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("Не выбран бэкап", "Выберите бэкап для удаления");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Подтверждение удаления");
        confirm.setHeaderText("Удаление бэкапа: " + selected.getName());
        confirm.setContentText("Вы уверены?");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                try {
                    boolean deleted = backupService.deleteBackup(selected);
                    if (deleted) {
                        showInfo("Успех", "Бэкап удален");
                        loadBackups();
                    } else {
                        showWarning("Ошибка", "Не удалось удалить бэкап");
                    }
                } catch (Exception e) {
                    showError("Ошибка удаления", e.getMessage());
                }
            }
        });
    }

    private void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showWarning(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    private void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}