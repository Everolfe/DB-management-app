package com.github.everolfe.controller;

import com.github.everolfe.config.DatabaseConfig;
import com.github.everolfe.export.DataExporter;
import com.github.everolfe.model.SavedQuery;
import com.github.everolfe.service.ExportService;
import com.github.everolfe.service.QueryService;
import java.sql.Connection;
import java.sql.DriverManager;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

public class QueryManagerController {
    private DatabaseConfig config;
    private TableView<SavedQuery> queriesTableView;
    private TextArea sqlEditorTextArea;
    private TableView<Map<String, Object>> resultsTableView;
    private TextField searchField;
    private Label statsLabel;
    private ExportService exportService;
    private Long currentEditingQueryId = null; // Для отслеживания редактируемого запроса
    private Label queryTitleLabel;

    private QueryService queryService;
    private ObservableList<SavedQuery> queriesList = FXCollections.observableArrayList();
    private ObservableList<Map<String, Object>> resultsList = FXCollections.observableArrayList();



    private Connection connection;
    public QueryManagerController(DatabaseConfig config) {
        this.config = config;
        this.queryService = new QueryService(config);
        this.exportService = new ExportService(config);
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

    public BorderPane createQueryManagerUI() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        // Верхняя панель с кнопками
        ToolBar toolbar = createToolbar();
        root.setTop(toolbar);

        // Центральная часть
        SplitPane centerPanel = createCenterPanel();
        root.setCenter(centerPanel);

        // Загружаем запросы при запуске
        loadQueries();

        return root;
    }

    private ToolBar createToolbar() {
        ToolBar toolbar = new ToolBar();

        Button refreshButton = new Button("🔄 Обновить");
        Button newQueryButton = new Button("➕ Новый запрос");
        Button saveQueryButton = new Button("💾 Сохранить");
        Button editQueryButton = new Button("✏️ Редактировать");
        Button executeButton = new Button("▶️ Выполнить");
        Button deleteQueryButton = new Button("🗑️ Удалить");
        Button exportResultsButton = new Button("📊 Экспорт");

        refreshButton.setOnAction(e -> loadQueries());
        newQueryButton.setOnAction(e -> createNewQuery());
        saveQueryButton.setOnAction(e -> saveCurrentQuery());
        editQueryButton.setOnAction(e -> editSelectedQuery());
        executeButton.setOnAction(e -> executeQuery());
        deleteQueryButton.setOnAction(e -> deleteSelectedQuery());
        exportResultsButton.setOnAction(e -> exportResults());

        toolbar.getItems().addAll(
                refreshButton, new Separator(),
                newQueryButton, saveQueryButton, editQueryButton, executeButton, new Separator(),
                deleteQueryButton, new Separator(),
                exportResultsButton
        );

        return toolbar;
    }

    private void reconnect() {
        try {
            // Пытаемся переподключиться с текущими настройками
            queryService.reconnect();
            loadQueries();
            showInfo("Успех", "Переподключение выполнено успешно");
        } catch (Exception e) {
            showError("Ошибка", "Не удалось переподключиться: " + e.getMessage());
            // Можно предложить изменить настройки подключения
        }
    }
    private SplitPane createCenterPanel() {
        SplitPane splitPane = new SplitPane();
        splitPane.setDividerPositions(0.3, 0.7);

        // Левая часть: список запросов
        VBox queriesPanel = createQueriesPanel();

        // Правая часть: редактор и результаты
        SplitPane editorResultsPanel = new SplitPane();
        editorResultsPanel.setOrientation(javafx.geometry.Orientation.VERTICAL);
        editorResultsPanel.setDividerPositions(0.5);

        VBox editorPanel = createEditorPanel();
        VBox resultsPanel = createResultsPanel();

        editorResultsPanel.getItems().addAll(editorPanel, resultsPanel);

        splitPane.getItems().addAll(queriesPanel, editorResultsPanel);

        return splitPane;
    }

    private VBox createQueriesPanel() {
        VBox panel = new VBox(5);
        panel.setPadding(new Insets(5));

        // Панель поиска
        HBox searchPanel = new HBox(5);
        searchField = new TextField();
        searchField.setPromptText("Поиск запросов...");

        Button searchButton = new Button("🔍");
        searchButton.setOnAction(e -> searchQueries());

        searchPanel.getChildren().addAll(searchField, searchButton);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        Label label = new Label("💾 СОХРАНЕННЫЕ ЗАПРОСЫ");
        label.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        queriesTableView = new TableView<>();

        TableColumn<SavedQuery, String> nameCol = new TableColumn<>("Имя");
        TableColumn<SavedQuery, String> categoryCol = new TableColumn<>("Категория");
        TableColumn<SavedQuery, String> tableCol = new TableColumn<>("Таблица");
        TableColumn<SavedQuery, Boolean> labCol = new TableColumn<>("Лаб");

        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        nameCol.setPrefWidth(150);

        categoryCol.setCellValueFactory(new PropertyValueFactory<>("category"));
        categoryCol.setPrefWidth(100);

        tableCol.setCellValueFactory(new PropertyValueFactory<>("tableName"));
        tableCol.setPrefWidth(100);

        labCol.setCellValueFactory(new PropertyValueFactory<>("labQuery"));
        labCol.setCellFactory(col -> new TableCell<SavedQuery, Boolean>() {
            @Override
            protected void updateItem(Boolean item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item ? "✓" : "");
                    setStyle(item ? "-fx-text-fill: blue; -fx-font-weight: bold;" : "");
                }
            }
        });
        labCol.setPrefWidth(40);

        queriesTableView.getColumns().addAll(nameCol, categoryCol, tableCol, labCol);
        queriesTableView.setItems(queriesList);
        queriesTableView.setPrefHeight(400);
        queriesTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);;

        // Обработчик выбора запроса
        queriesTableView.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSelection, newSelection) -> {
                    if (newSelection != null) {
                        loadQueryIntoEditor(newSelection);
                    }
                });

        panel.getChildren().addAll(label, searchPanel, queriesTableView);
        VBox.setVgrow(queriesTableView, Priority.ALWAYS);

        return panel;
    }

    private void searchQueries() {
        String searchText = searchField.getText().trim();
        if (searchText.isEmpty()) {
            loadQueries();
        } else {
            try {
                List<SavedQuery> queries = queryService.searchQueries(searchText);
                queriesList.setAll(queries);
            } catch (Exception e) {
                showError("Ошибка поиска", e.getMessage());
            }
        }
    }

    private VBox createEditorPanel() {
        VBox panel = new VBox(5);
        panel.setPadding(new Insets(5));

        // Панель с названием запроса
        HBox titlePanel = new HBox(5);
        titlePanel.setAlignment(Pos.CENTER_LEFT);

        Label label = new Label("📝 SQL РЕДАКТОР");
        label.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        queryTitleLabel = new Label("");
        queryTitleLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: blue;");
        queryTitleLabel.setPadding(new Insets(0, 0, 0, 20));

        titlePanel.getChildren().addAll(label, queryTitleLabel);

        sqlEditorTextArea = new TextArea();
        sqlEditorTextArea.setPromptText("Введите SQL запрос здесь...");
        sqlEditorTextArea.setStyle("-fx-font-family: 'Monospaced'; -fx-font-size: 12px;");
        sqlEditorTextArea.setPrefHeight(200);

        // Статистика запросов
        statsLabel = new Label();
        updateStatsLabel();

        panel.getChildren().addAll(titlePanel, sqlEditorTextArea, statsLabel);
        VBox.setVgrow(sqlEditorTextArea, Priority.ALWAYS);

        return panel;
    }

    private void updateStatsLabel() {
        try {
            Map<String, Integer> stats = queryService.getQueryStatistics();
            String statsText = String.format(
                    "📊 Статистика: Всего: %d | Лабораторных: %d | Пользовательских: %d",
                    stats.get("Всего запросов"),
                    stats.get("Лабораторных"),
                    stats.get("Пользовательских")
            );
            statsLabel.setText(statsText);
            statsLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: gray;");
        } catch (Exception e) {
            statsLabel.setText("Не удалось загрузить статистику: " + e.getMessage());
            statsLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: red;");
        }
    }

    private VBox createResultsPanel() {
        VBox panel = new VBox(5);
        panel.setPadding(new Insets(5));

        Label label = new Label("📊 РЕЗУЛЬТАТЫ");
        label.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        resultsTableView = new TableView<>();
        resultsTableView.setItems(resultsList);
        resultsTableView.setPrefHeight(200);

        // Включаем автоподгонку ширины колонок
        resultsTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        panel.getChildren().addAll(label, resultsTableView);
        VBox.setVgrow(resultsTableView, Priority.ALWAYS);

        return panel;
    }

    private void loadQueries() {
        try {
            if(connection == null || connection.isClosed()) {
                queryService.reconnect();
            }
            List<SavedQuery> queries = queryService.getAllQueries();
            queriesList.setAll(queries);
            updateStatsLabel();

            // Сбрасываем текущий редактируемый запрос
            currentEditingQueryId = null;
            queryTitleLabel.setText("");

            if (!queries.isEmpty()) {
                queriesTableView.getSelectionModel().selectFirst();
            }
        } catch (Exception e) {
            showError("Ошибка загрузки запросов", e.getMessage());
        }
    }


    private void loadQueryIntoEditor(SavedQuery query) {
        if (query != null) {
            sqlEditorTextArea.setText(query.getSqlText());
            currentEditingQueryId = query.getId();

            // Отображаем название запроса
            String titleText = query.getName();
            queryTitleLabel.setText(titleText);

        }
    }

    private void createNewQuery() {
        sqlEditorTextArea.clear();
        queriesTableView.getSelectionModel().clearSelection();
        currentEditingQueryId = null;
        queryTitleLabel.setText("");
        queryTitleLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 12px; -fx-text-fill: blue;");
        queryTitleLabel.setText("Новый запрос");
    }


    private void editSelectedQuery() {
        SavedQuery selected = queriesTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("Не выбран запрос", "Выберите запрос для редактирования");
            return;
        }

        String currentSql = sqlEditorTextArea.getText().trim();
        if (currentSql.isEmpty()) {
            // Если в редакторе пусто, загружаем запрос
            loadQueryIntoEditor(selected);
            return;
        }

        // Показываем диалог редактирования метаданных запроса
        showEditQueryDialog(selected);
    }

    private void showEditQueryDialog(SavedQuery query) {
        Dialog<SavedQuery> dialog = new Dialog<>();
        dialog.setTitle("Редактирование запроса");
        dialog.setHeaderText("Редактирование запроса: " + query.getName());

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 150, 10, 10));

        TextField nameField = new TextField(query.getName());
        nameField.setPromptText("Название запроса");

        ComboBox<String> categoryCombo = new ComboBox<>();
        categoryCombo.getItems().addAll(
                "Пользовательский",
                "Лабораторная работа",
                "Администрирование",
                "Аналитика",
                "Отчеты",
                "Тестирование"
        );
        categoryCombo.setValue(query.getCategory());

        TextField tableField = new TextField(query.getTableName() != null ? query.getTableName() : "");
        tableField.setPromptText("Название таблицы (опционально)");

        TextArea descriptionArea = new TextArea(query.getDescription() != null ? query.getDescription() : "");
        descriptionArea.setPromptText("Описание запроса");
        descriptionArea.setPrefRowCount(3);

        CheckBox labCheck = new CheckBox("Лабораторный запрос");
        labCheck.setSelected(query.isLabQuery());

        TextArea sqlTextArea = new TextArea(sqlEditorTextArea.getText());
        sqlTextArea.setPromptText("SQL запрос");
        sqlTextArea.setPrefRowCount(5);
        sqlTextArea.setStyle("-fx-font-family: 'Monospaced';");

        grid.add(new Label("Название:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Категория:"), 0, 1);
        grid.add(categoryCombo, 1, 1);
        grid.add(new Label("Таблица:"), 0, 2);
        grid.add(tableField, 1, 2);
        grid.add(new Label("Описание:"), 0, 3);
        grid.add(descriptionArea, 1, 3);
        grid.add(new Label("SQL:"), 0, 4);
        grid.add(sqlTextArea, 1, 4);
        grid.add(labCheck, 1, 5);

        // Растягиваем текстовые поля
        GridPane.setColumnSpan(sqlTextArea, 2);
        GridPane.setColumnSpan(descriptionArea, 2);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                SavedQuery updatedQuery = new SavedQuery();
                updatedQuery.setId(query.getId());
                updatedQuery.setName(nameField.getText());
                updatedQuery.setCategory(categoryCombo.getValue());
                updatedQuery.setSqlText(sqlTextArea.getText());
                updatedQuery.setDescription(descriptionArea.getText());
                updatedQuery.setTableName(tableField.getText().trim());
                updatedQuery.setLabQuery(labCheck.isSelected());
                return updatedQuery;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(updatedQuery -> {
            if (updatedQuery.getName().trim().isEmpty()) {
                showWarning("Ошибка", "Название запроса не может быть пустым");
                return;
            }

            if (updatedQuery.getSqlText().trim().isEmpty()) {
                showWarning("Ошибка", "SQL запрос не может быть пустым");
                return;
            }

            try {
                int affected = queryService.updateQuery(updatedQuery);
                if (affected > 0) {
                    showInfo("Успех", "Запрос успешно обновлен");
                    sqlEditorTextArea.setText(updatedQuery.getSqlText());
                    loadQueries();

                    // Выделяем обновленный запрос
                    queriesTableView.getItems().stream()
                            .filter(q -> q.getId().equals(updatedQuery.getId()))
                            .findFirst()
                            .ifPresent(q -> queriesTableView.getSelectionModel().select(q));
                } else {
                    showWarning("Ошибка", "Не удалось обновить запрос");
                }
            } catch (Exception e) {
                showError("Ошибка обновления", e.getMessage());
            }
        });
    }

    private void saveCurrentQuery() {
        String sql = sqlEditorTextArea.getText().trim();
        if (sql.isEmpty()) {
            showWarning("Пустой запрос", "Введите SQL запрос для сохранения");
            return;
        }

        // Проверяем, редактируем ли мы существующий запрос
        if (currentEditingQueryId != null) {
            SavedQuery selected = queriesTableView.getSelectionModel().getSelectedItem();
            if (selected != null && selected.getId().equals(currentEditingQueryId)) {
                // Обновляем существующий запрос
                selected.setSqlText(sql);
                try {
                    int affected = queryService.updateQuery(selected);
                    if (affected > 0) {
                        showInfo("Успех", "Запрос обновлен");
                        loadQueries();
                    }
                } catch (Exception e) {
                    showError("Ошибка обновления", e.getMessage());
                }
                return;
            }
        }

        // Иначе сохраняем как новый запрос
        String tableName = extractTableName(sql);

        Dialog<SavedQuery> dialog = new Dialog<>();
        dialog.setTitle("Сохранение запроса");
        dialog.setHeaderText("Введите информацию о запросе");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 150, 10, 10));

        TextField nameField = new TextField();
        nameField.setPromptText("Название запроса");

        ComboBox<String> categoryCombo = new ComboBox<>();
        categoryCombo.getItems().addAll(
                "Пользовательский",
                "Лабораторная работа",
                "Администрирование",
                "Аналитика",
                "Отчеты",
                "Тестирование"
        );
        categoryCombo.setValue("Пользовательский");

        TextField tableField = new TextField(tableName);
        tableField.setPromptText("Название таблицы (опционально)");

        TextArea descriptionArea = new TextArea();
        descriptionArea.setPromptText("Описание запроса");
        descriptionArea.setPrefRowCount(3);

        CheckBox labCheck = new CheckBox("Лабораторный запрос");

        grid.add(new Label("Название:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Категория:"), 0, 1);
        grid.add(categoryCombo, 1, 1);
        grid.add(new Label("Таблица:"), 0, 2);
        grid.add(tableField, 1, 2);
        grid.add(new Label("Описание:"), 0, 3);
        grid.add(descriptionArea, 1, 3);
        grid.add(labCheck, 1, 4);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                SavedQuery query = new SavedQuery();
                query.setName(nameField.getText());
                query.setCategory(categoryCombo.getValue());
                query.setSqlText(sql);
                query.setDescription(descriptionArea.getText());
                query.setTableName(tableField.getText().trim());
                query.setLabQuery(labCheck.isSelected());
                return query;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(query -> {
            if (query.getName().trim().isEmpty()) {
                showWarning("Ошибка", "Название запроса не может быть пустым");
                return;
            }

            try {
                Long id = queryService.saveQuery(query);
                if (id != null) {
                    showInfo("Успех", "Запрос сохранен с ID: " + id);
                    loadQueries();
                    currentEditingQueryId = id;
                }
            } catch (Exception e) {
                showError("Ошибка сохранения", e.getMessage());
            }
        });
    }

    private String extractTableName(String sql) {
        sql = sql.toLowerCase().trim();

        // Пытаемся извлечь имя таблицы из запроса
        if (sql.contains("from")) {
            String[] parts = sql.split("from");
            if (parts.length > 1) {
                String tablePart = parts[1].trim();
                // Удаляем условия WHERE, JOIN и т.д.
                tablePart = tablePart.split("\\s+")[0];
                tablePart = tablePart.replaceAll("[\";`]", "");
                return tablePart;
            }
        } else if (sql.contains("update")) {
            String[] parts = sql.split("update");
            if (parts.length > 1) {
                String tablePart = parts[1].trim().split("\\s+")[0];
                return tablePart.replaceAll("[\";`]", "");
            }
        } else if (sql.contains("insert into")) {
            String[] parts = sql.split("insert into");
            if (parts.length > 1) {
                String tablePart = parts[1].trim().split("\\s+")[0];
                return tablePart.replaceAll("[\";`]", "");
            }
        }
        return "";
    }

    private void executeQuery() {
        String sql = sqlEditorTextArea.getText().trim();
        if (sql.isEmpty()) {
            showWarning("Пустой запрос", "Введите SQL запрос для выполнения");
            return;
        }

        try {
            List<Map<String, Object>> results = queryService.executeQuery(sql);
            displayResults(results);

            // Предлагаем сохранить, если это новый запрос
            SavedQuery selected = queriesTableView.getSelectionModel().getSelectedItem();
            if (selected == null && !sql.trim().toLowerCase().startsWith("select")) {
                autoSaveQuery(sql);
            }

        } catch (Exception e) {
            showError("Ошибка выполнения", e.getMessage());
        }
    }

    private void displayResults(List<Map<String, Object>> results) {
        resultsList.clear();
        resultsTableView.getColumns().clear();

        if (results == null || results.isEmpty()) {
            // Для не-SELECT запросов или пустых результатов
            Map<String, Object> statusRow = new HashMap<>();
            statusRow.put("Статус", "Успешно");
            statusRow.put("Сообщение", "Запрос выполнен");
            statusRow.put("Тип", "Команда выполнена");
            resultsList.add(statusRow);

            TableColumn<Map<String, Object>, String> statusCol = new TableColumn<>("Статус");
            TableColumn<Map<String, Object>, String> messageCol = new TableColumn<>("Сообщение");
            TableColumn<Map<String, Object>, String> typeCol = new TableColumn<>("Тип");

            statusCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                    data.getValue().get("Статус").toString()
            ));
            messageCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                    data.getValue().get("Сообщение").toString()
            ));
            typeCol.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                    data.getValue().get("Тип").toString()
            ));

            resultsTableView.getColumns().addAll(statusCol, messageCol, typeCol);
            return;
        }

        // Создаем колонки на основе первой строки
        Map<String, Object> firstRow = results.get(0);
        for (String columnName : firstRow.keySet()) {
            TableColumn<Map<String, Object>, Object> column = new TableColumn<>(columnName);
            column.setCellValueFactory(data -> {
                Object value = data.getValue().get(columnName);
                if (value == null) {
                    //return new javafx.beans.property.SimpleStringProperty("NULL");
                }
                return new javafx.beans.property.SimpleObjectProperty<>(value);
            });

            column.setPrefWidth(120);
            column.setMinWidth(80);
            column.setResizable(true);
            column.setSortable(true);

            resultsTableView.getColumns().add(column);
        }

        resultsList.setAll(results);

        // Показываем информацию о количестве строк
        showInfo("Результаты",
                String.format("Найдено %d строк", results.size()));
    }

    private void autoSaveQuery(String sql) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Сохранить запрос?");
        alert.setHeaderText("Хотите сохранить этот запрос?");
        alert.setContentText("Запрос будет сохранен как 'Новый запрос'");

        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                SavedQuery query = new SavedQuery();
                query.setName("Новый запрос");
                query.setSqlText(sql);
                query.setCategory("Пользовательский");
                query.setTableName(extractTableName(sql));

                try {
                    Long id = queryService.saveQuery(query);
                    if (id != null) {
                        currentEditingQueryId = id;
                    }
                    loadQueries();
                    showInfo("Сохранено", "Запрос успешно сохранен");
                } catch (Exception e) {
                    showError("Ошибка сохранения", e.getMessage());
                }
            }
        });
    }

    private void loadLabQueries() {
        try {
            queryService.createLabQueries();
            loadQueries();
            showInfo("Лабораторные запросы", "Лабораторные запросы 5-6 работы загружены");
        } catch (Exception e) {
            showError("Ошибка загрузки", e.getMessage());
        }
    }

    private void deleteSelectedQuery() {
        SavedQuery selected = queriesTableView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("Не выбран запрос", "Выберите запрос для удаления");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Подтверждение удаления");
        confirm.setHeaderText("Удаление запроса: " + selected.getName());
        confirm.setContentText("Вы уверены?");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                try {
                    queryService.deleteQuery(selected.getId());
                    loadQueries();
                    sqlEditorTextArea.clear();
                    currentEditingQueryId = null;
                    showInfo("Успех", "Запрос удален");
                } catch (Exception e) {
                    showError("Ошибка удаления", e.getMessage());
                }
            }
        });
    }

    // Обновим метод exportResults
    private void exportResults() {
        if (resultsList.isEmpty()) {
            showWarning("Нет данных", "Нет результатов для экспорта");
            return;
        }

        // Диалог выбора формата
        ChoiceDialog<DataExporter.ExportFormat> formatDialog = new ChoiceDialog<>(
                DataExporter.ExportFormat.EXCEL,
                DataExporter.ExportFormat.values()
        );
        formatDialog.setTitle("Выбор формата экспорта");
        formatDialog.setHeaderText("Выберите формат для экспорта");
        formatDialog.setContentText("Формат:");

        formatDialog.showAndWait().ifPresent(format -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Сохранить результаты");

            // Устанавливаем фильтры в зависимости от формата
            FileChooser.ExtensionFilter filter = new FileChooser.ExtensionFilter(
                    exportService.getFormatDescription(format),
                    "*" + exportService.getFileExtension(format)
            );
            fileChooser.getExtensionFilters().add(filter);

            fileChooser.setInitialFileName("query_results" + exportService.getFileExtension(format));

            File file = fileChooser.showSaveDialog(resultsTableView.getScene().getWindow());

            if (file != null) {
                try {
                    exportService.exportQueryResults(resultsList,
                            "QueryResults", format, file);
                    showInfo("Экспорт завершен",
                            "Результаты успешно экспортированы в:\n" + file.getName() +
                                    "\nФормат: " + format);
                } catch (Exception e) {
                    showError("Ошибка экспорта", e.getMessage());
                }
            }
        });
    }

    private void exportToCSV(File file) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            // Записываем заголовки
            if (!resultsList.isEmpty()) {
                Map<String, Object> firstRow = resultsList.get(0);
                writer.write(String.join(";", firstRow.keySet()));
                writer.newLine();

                // Записываем данные
                for (Map<String, Object> row : resultsList) {
                    List<String> values = new ArrayList<>();
                    for (Object value : row.values()) {
                        String strValue = (value != null) ? value.toString() : "";
                        // Экранируем точки с запятой и кавычки
                        strValue = strValue.replace("\"", "\"\"");
                        if (strValue.contains(";") || strValue.contains("\"") || strValue.contains("\n")) {
                            strValue = "\"" + strValue + "\"";
                        }
                        values.add(strValue);
                    }
                    writer.write(String.join(";", values));
                    writer.newLine();
                }
            }
        }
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