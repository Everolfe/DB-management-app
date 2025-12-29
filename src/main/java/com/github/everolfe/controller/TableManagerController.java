package com.github.everolfe.controller;

import com.github.everolfe.config.DatabaseConfig;
import com.github.everolfe.export.DataExporter;
import com.github.everolfe.service.ExportService;
import com.github.everolfe.validation.DataValidator;
import com.github.everolfe.validation.ValidationResult;
import com.github.everolfe.validation.ValidatingTableCell;
import com.github.everolfe.model.BackupInfo;
import com.github.everolfe.service.BackupService;
import com.github.everolfe.model.TableInfo;
import com.github.everolfe.model.ColumnInfo;
import com.github.everolfe.service.TableService;
import java.io.File;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.util.*;

public class TableManagerController {
    private TableView<TableInfo> tablesTableView;
    private TableView<ColumnInfo> columnsTableView;
    private TableView<Map<String, Object>> dataTableView;
    private ExportService exportService;

    private TableService tableService;
    private ObservableList<TableInfo> tablesList = FXCollections.observableArrayList();
    private ObservableList<ColumnInfo> columnsList = FXCollections.observableArrayList();
    private ObservableList<Map<String, Object>> dataList = FXCollections.observableArrayList();

    private TableInfo currentTable = null;
    private List<String> currentPrimaryKeys = new ArrayList<>();

    private Map<String, ColumnInfo> currentColumnInfo = new HashMap<>();
    private DatabaseConfig config;

    // Тулбары
    private ToolBar tablesToolbar;
    private ToolBar columnsToolbar;
    private ToolBar dataToolbar;

    public TableManagerController(DatabaseConfig config) {
        this.config = config;
        this.tableService = new TableService(config);
        this.exportService = new ExportService(config);
    }

    public BorderPane createTableManagerUI() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(10));

        // Создаем отдельные тулбары
        createToolbars();

        // Верхняя панель с кнопкой переподключения
        HBox topPanel = new HBox(10);
        Button reconnectButton = new Button("Переподключиться");
        Button refreshTablesButton = new Button("🔄 Обновить");
        reconnectButton.setOnAction(e -> reconnect());
        refreshTablesButton.setOnAction(e -> loadTables());
        topPanel.getChildren().addAll(reconnectButton,refreshTablesButton);
        root.setTop(topPanel);

        // Центральная часть: таблицы, колонки и данные с отдельными тулбарами
        VBox centerPanel = createCenterPanel();
        root.setCenter(centerPanel);

        // Загружаем таблицы при запуске
        loadTables();

        return root;
    }

    private void reconnect() {
        try {
            // Пытаемся переподключиться с текущими настройками
            tableService.reconnect();
            loadTables(); // Перезагружаем данные
            showInfo("Успех", "Переподключение выполнено успешно");
        } catch (Exception e) {
            showError("Ошибка", "Не удалось переподключиться: " + e.getMessage());
            // Можно предложить изменить настройки подключения
        }
    }

    private void createToolbars() {
        // Тулбар для таблиц
        tablesToolbar = createTablesToolbar();

        // Тулбар для колонок
        columnsToolbar = createColumnsToolbar();

        // Тулбар для данных (строк)
        dataToolbar = createDataToolbar();
    }

    private ToolBar createTablesToolbar() {
        ToolBar toolbar = new ToolBar();
        toolbar.getStyleClass().add("tables-toolbar");

        Button createTableButton = new Button("➕ Создать таблицу");
        Button dropTableButton = new Button("🗑️ Удалить таблицу");

        // Кнопки для backup таблиц
        Button backupTableButton = new Button("💾 Создать бэкап таблицы");
        Button backupStructureButton = new Button("📋 Бэкап структуры");
        Button backupDataButton = new Button("📊 Бэкап данных");

        // Кнопки экспорта
        Button exportTableButton = new Button("📤 Экспорт таблицы");

        // Обработчики событий
        createTableButton.setOnAction(e -> showCreateTableDialog());
        dropTableButton.setOnAction(e -> dropSelectedTable());

        // Обработчики для backup
        backupTableButton.setOnAction(e -> backupSelectedTable(BackupInfo.BackupType.SINGLE_TABLE));
        backupStructureButton.setOnAction(e -> backupSelectedTable(BackupInfo.BackupType.SCHEMA_ONLY));
        backupDataButton.setOnAction(e -> backupSelectedTable(BackupInfo.BackupType.DATA_ONLY));

        exportTableButton.setOnAction(e -> exportCurrentTable());

        toolbar.getItems().addAll(
                new Separator(),
                createTableButton,
                dropTableButton,
                new Separator(),
                backupTableButton,
                backupStructureButton,
                backupDataButton,
                new Separator(),
                exportTableButton
        );

        return toolbar;
    }

    private ToolBar createColumnsToolbar() {
        ToolBar toolbar = new ToolBar();
        toolbar.getStyleClass().add("columns-toolbar");

        Button addColumnButton = new Button("➕ Добавить колонку");
        Button renameColumnButton = new Button("✏️ Переименовать колонку");
        Button dropColumnButton = new Button("🗑️ Удалить колонку");

        // Обработчики событий
        addColumnButton.setOnAction(e -> showAddColumnDialog());
        dropColumnButton.setOnAction(e -> dropSelectedColumn());
        renameColumnButton.setOnAction(e -> renameSelectedColumn());

        toolbar.getItems().addAll(
                addColumnButton,
                dropColumnButton,
                renameColumnButton
        );

        return toolbar;
    }

    private ToolBar createDataToolbar() {
        ToolBar toolbar = new ToolBar();
        toolbar.getStyleClass().add("data-toolbar");

        Button addRowButton = new Button("➕ Добавить строку");
        Button deleteRowButton = new Button("🗑️ Удалить строку");
        Button saveChangesButton = new Button("💾 Сохранить изменения");


        // Обработчики событий
        addRowButton.setOnAction(e -> addNewRow());
        deleteRowButton.setOnAction(e -> deleteSelectedRow());
        saveChangesButton.setOnAction(e -> saveAllChanges());


        toolbar.getItems().addAll(
                addRowButton,
                deleteRowButton,
                saveChangesButton,
                new Separator()
        );

        return toolbar;
    }

    private void exportCurrentTable() {
        if (currentTable == null) {
            showWarning("Не выбрана таблица", "Пожалуйста, выберите таблицу для экспорта");
            return;
        }

        // Диалог выбора формата
        ChoiceDialog<DataExporter.ExportFormat> formatDialog = new ChoiceDialog<>(
                DataExporter.ExportFormat.EXCEL,
                DataExporter.ExportFormat.values()
        );
        formatDialog.setTitle("Экспорт таблицы");
        formatDialog.setHeaderText("Экспорт таблицы: " + currentTable.getFullName());
        formatDialog.setContentText("Выберите формат:");

        formatDialog.showAndWait().ifPresent(format -> {
            FileChooser fileChooser = new FileChooser();
            fileChooser.setTitle("Экспорт таблицы");

            FileChooser.ExtensionFilter filter = new FileChooser.ExtensionFilter(
                    exportService.getFormatDescription(format),
                    "*" + exportService.getFileExtension(format)
            );
            fileChooser.getExtensionFilters().add(filter);

            fileChooser.setInitialFileName(
                    currentTable.getName() + "_export" + exportService.getFileExtension(format)
            );

            File file = fileChooser.showSaveDialog(tablesTableView.getScene().getWindow());

            if (file != null) {
                try {
                    exportService.exportTableData(
                            currentTable.getSchema(),
                            currentTable.getName(),
                            format,
                            file
                    );

                    showInfo("Экспорт завершен",
                            "Таблица '" + currentTable.getName() + "' успешно экспортирована в:\n" +
                                    file.getName() + "\nФормат: " + format);

                } catch (Exception e) {
                    showError("Ошибка экспорта", e.getMessage());
                }
            }
        });
    }

    private void backupSelectedTable(BackupInfo.BackupType backupType) {
        TableInfo selectedTable = tablesTableView.getSelectionModel().getSelectedItem();
        if (selectedTable == null) {
            showWarning("Не выбрана таблица", "Пожалуйста, выберите таблицу для резервного копирования");
            return;
        }
        createTableBackup(selectedTable, backupType);

    }


    private void renameSelectedColumn() {
        TableInfo selectedTable = tablesTableView.getSelectionModel().getSelectedItem();
        ColumnInfo selectedColumn = columnsTableView.getSelectionModel().getSelectedItem();

        if (selectedTable == null || selectedColumn == null) {
            showWarning("Не выбрано", "Пожалуйста, выберите таблицу и колонку");
            return;
        }

        Dialog<Map<String, String>> dialog = new Dialog<>();
        dialog.setTitle("Переименование колонки");
        dialog.setHeaderText("Переименовать колонку в таблице: " + selectedTable.getName());

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        Label currentNameLabel = new Label("Текущее имя:");
        TextField currentNameField = new TextField(selectedColumn.getName());
        currentNameField.setEditable(false);
        currentNameField.setStyle("-fx-background-color: #f0f0f0;");

        Label newNameLabel = new Label("Новое имя:");
        TextField newNameField = new TextField();
        newNameField.setPromptText("Введите новое имя колонки");

        // Показываем информацию о типе колонки
        Label typeLabel = new Label("Тип данных:");
        TextField typeField = new TextField(selectedColumn.getType());
        typeField.setEditable(false);
        typeField.setStyle("-fx-background-color: #f0f0f0;");

        grid.add(currentNameLabel, 0, 0);
        grid.add(currentNameField, 1, 0);
        grid.add(newNameLabel, 0, 1);
        grid.add(newNameField, 1, 1);
        grid.add(typeLabel, 0, 2);
        grid.add(typeField, 1, 2);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // Валидация - проверяем, что новое имя не пустое
        final Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            if (newNameField.getText().trim().isEmpty()) {
                showWarning("Ошибка", "Новое имя колонки не может быть пустым");
                event.consume();
            } else if (newNameField.getText().trim().equalsIgnoreCase(selectedColumn.getName())) {
                showWarning("Ошибка", "Новое имя совпадает с текущим");
                event.consume();
            }
        });

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                Map<String, String> result = new HashMap<>();
                result.put("oldName", selectedColumn.getName());
                result.put("newName", newNameField.getText().trim());
                return result;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(result -> {
            String oldName = result.get("oldName");
            String newName = result.get("newName");

            // Показываем предупреждение о последствиях
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Подтверждение переименования");
            confirm.setHeaderText("Переименование колонки: " + oldName + " → " + newName);
            confirm.setContentText("Внимание! Переименование колонки может повлиять на:\n" +
                    "• SQL запросы, которые ссылаются на эту колонку\n" +
                    "• Ограничения (constraints)\n" +
                    "• Индексы\n" +
                    "• Внешние ключи\n\n" +
                    "Вы уверены, что хотите продолжить?");

            confirm.showAndWait().ifPresent(response -> {
                if (response == ButtonType.OK) {
                    try {
                        tableService.renameColumn(
                                selectedTable.getSchema(),
                                selectedTable.getName(),
                                oldName,
                                newName
                        );

                        showInfo("Успех", "Колонка успешно переименована");

                        // Обновляем отображение
                        loadTables();

                        // Автоматически выбираем обновленную таблицу
                        for (TableInfo table : tablesList) {
                            if (table.getFullName().equals(selectedTable.getFullName())) {
                                tablesTableView.getSelectionModel().select(table);
                                break;
                            }
                        }

                    } catch (Exception e) {
                        showError("Ошибка переименования колонки", e.getMessage());
                    }
                }
            });
        });
    }

    private VBox createCenterPanel() {
        VBox centerPanel = new VBox(10);

        // Панель таблиц с тулбаром
        VBox tablesSection = new VBox(5);
        tablesSection.getChildren().addAll(tablesToolbar, createTablesSection());

        // Панель колонок с тулбаром
        VBox columnsSection = new VBox(5);
        columnsSection.getChildren().addAll(columnsToolbar, createColumnsSection());

        // Панель данных с тулбаром
        VBox dataSection = new VBox(5);
        dataSection.getChildren().addAll(dataToolbar, createDataSection());

        // Располагаем секции горизонтально (таблицы и колонки) и вертикально (данные)
        HBox topSections = new HBox(10);
        topSections.getChildren().addAll(tablesSection, columnsSection);
        HBox.setHgrow(tablesSection, Priority.ALWAYS);
        HBox.setHgrow(columnsSection, Priority.ALWAYS);

        centerPanel.getChildren().addAll(topSections, dataSection);
        VBox.setVgrow(dataSection, Priority.ALWAYS);

        return centerPanel;
    }

    private VBox createTablesSection() {
        VBox tablesPanel = new VBox(5);
        tablesPanel.setPadding(new Insets(5));
        tablesPanel.getStyleClass().add("tables-section");

        Label tablesLabel = new Label("📊 ТАБЛИЦЫ");
        tablesLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        tablesTableView = new TableView<>();

        TableColumn<TableInfo, String> schemaColumn = new TableColumn<>("Схема");
        TableColumn<TableInfo, String> tableNameColumn = new TableColumn<>("Имя таблицы");
        TableColumn<TableInfo, Long> rowCountColumn = new TableColumn<>("Строк");

        schemaColumn.setCellValueFactory(new PropertyValueFactory<>("schema"));
        schemaColumn.setPrefWidth(100); // Увеличил для равномерности

        tableNameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        tableNameColumn.setPrefWidth(150);

        rowCountColumn.setCellValueFactory(new PropertyValueFactory<>("rowCount"));
        rowCountColumn.setPrefWidth(100); // Увеличил для равномерности

        tablesTableView.getColumns().addAll(schemaColumn, tableNameColumn, rowCountColumn);
        tablesTableView.setItems(tablesList);
        tablesTableView.setPrefHeight(200);

        // Настройки для равномерного распределения
        tablesTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tablesTableView.setTableMenuButtonVisible(false);

        // Сделаем колонки равномерно расширяемыми
        schemaColumn.prefWidthProperty().bind(tablesTableView.widthProperty().multiply(0.33));
        tableNameColumn.prefWidthProperty().bind(tablesTableView.widthProperty().multiply(0.34));
        rowCountColumn.prefWidthProperty().bind(tablesTableView.widthProperty().multiply(0.33));

        // Добавляем контекстное меню для таблиц
        setupTablesContextMenu();

        tablesPanel.getChildren().addAll(tablesLabel, tablesTableView);
        VBox.setVgrow(tablesTableView, Priority.ALWAYS);

        return tablesPanel;
    }

    private VBox createColumnsSection() {
        VBox columnsPanel = new VBox(5);
        columnsPanel.setPadding(new Insets(5));
        columnsPanel.getStyleClass().add("columns-section");

        Label columnsLabel = new Label("📋 КОЛОНКИ");
        columnsLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        columnsTableView = new TableView<>();

        TableColumn<ColumnInfo, String> columnNameColumn = new TableColumn<>("Имя колонки");
        TableColumn<ColumnInfo, String> columnTypeColumn = new TableColumn<>("Тип данных");
        TableColumn<ColumnInfo, Boolean> nullableColumn = new TableColumn<>("Null?");
        TableColumn<ColumnInfo, Boolean> pkColumn = new TableColumn<>("PK");

        columnNameColumn.setCellValueFactory(new PropertyValueFactory<>("name"));
        columnNameColumn.setPrefWidth(120);

        columnTypeColumn.setCellValueFactory(new PropertyValueFactory<>("type"));
        columnTypeColumn.setPrefWidth(100);

        nullableColumn.setCellValueFactory(new PropertyValueFactory<>("nullable"));
        nullableColumn.setCellFactory(col -> new TableCell<ColumnInfo, Boolean>() {
            @Override
            protected void updateItem(Boolean item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item ? "✓" : "✗");
                    setStyle(item ? "-fx-text-fill: green;" : "-fx-text-fill: red;");
                }
            }
        });
        nullableColumn.setPrefWidth(50);

        pkColumn.setCellValueFactory(new PropertyValueFactory<>("primaryKey"));
        pkColumn.setCellFactory(col -> new TableCell<ColumnInfo, Boolean>() {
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
        pkColumn.setPrefWidth(40);

        columnsTableView.getColumns().addAll(columnNameColumn, columnTypeColumn, nullableColumn, pkColumn);
        columnsTableView.setItems(columnsList);
        columnsTableView.setPrefHeight(200);

        // Настройки для равномерного распределения
        columnsTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        columnsTableView.setTableMenuButtonVisible(false);

        // Сделаем колонки равномерно расширяемыми (4 колонки = по 25% каждая)
        columnNameColumn.prefWidthProperty().bind(columnsTableView.widthProperty().multiply(0.25));
        columnTypeColumn.prefWidthProperty().bind(columnsTableView.widthProperty().multiply(0.25));
        nullableColumn.prefWidthProperty().bind(columnsTableView.widthProperty().multiply(0.25));
        pkColumn.prefWidthProperty().bind(columnsTableView.widthProperty().multiply(0.25));

        columnsPanel.getChildren().addAll(columnsLabel, columnsTableView);
        VBox.setVgrow(columnsTableView, Priority.ALWAYS);

        return columnsPanel;
    }
    private VBox createDataSection() {
        VBox dataPanel = new VBox(5);
        dataPanel.setPadding(new Insets(5));
        dataPanel.getStyleClass().add("data-section");

        Label dataLabel = new Label("📄 ДАННЫЕ ТАБЛИЦЫ");
        dataLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        HBox tableInfoPanel = createTableInfoPanel();

        dataTableView = new TableView<>();

        ScrollPane dataScrollPane = new ScrollPane(dataTableView);
        dataScrollPane.setFitToWidth(true);
        dataScrollPane.setFitToHeight(false);
        dataScrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        dataScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        dataScrollPane.setMinHeight(200);
        dataScrollPane.setPrefHeight(400);


        dataTableView.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox dataContainer = new VBox(10, dataScrollPane);
        VBox.setVgrow(dataScrollPane, Priority.ALWAYS);

        dataPanel.getChildren().addAll(dataLabel, tableInfoPanel, dataContainer);
        VBox.setVgrow(dataContainer, Priority.ALWAYS);

        return dataPanel;
    }

    private void setupTablesContextMenu() {
        tablesTableView.setRowFactory(tv -> {
            TableRow<TableInfo> row = new TableRow<>();

            ContextMenu contextMenu = new ContextMenu();
            MenuItem backupMenuItem = new MenuItem("💾 Создать бэкап таблицы");
            MenuItem backupStructureMenuItem = new MenuItem("📋 Бэкап структуры");
            MenuItem backupDataMenuItem = new MenuItem("📊 Бэкап данных");

            backupMenuItem.setOnAction(e -> {
                TableInfo table = row.getItem();
                if (table != null) {
                    createTableBackup(table, BackupInfo.BackupType.SINGLE_TABLE);
                }
            });

            backupStructureMenuItem.setOnAction(e -> {
                TableInfo table = row.getItem();
                if (table != null) {
                    createTableBackup(table, BackupInfo.BackupType.SCHEMA_ONLY);
                }
            });

            backupDataMenuItem.setOnAction(e -> {
                TableInfo table = row.getItem();
                if (table != null) {
                    createTableBackup(table, BackupInfo.BackupType.DATA_ONLY);
                }
            });

            contextMenu.getItems().addAll(
                    backupMenuItem, backupStructureMenuItem, backupDataMenuItem
            );

            row.contextMenuProperty().bind(
                    javafx.beans.binding.Bindings.when(row.emptyProperty())
                            .then((ContextMenu) null)
                            .otherwise(contextMenu)
            );

            return row;
        });
    }

    private void createTableBackup(TableInfo table, BackupInfo.BackupType backupType) {
        try {
            BackupService backupService = new BackupService();
            BackupInfo backup = backupService.createTableBackup(
                    table.getSchema(), table.getName(), backupType
            );

            showInfo("Бэкап создан",
                    "Бэкап таблицы '" + table.getName() + "' успешно создан\n" +
                            "Тип: " + backupType + "\n" +
                            "Размер: " + backup.getFormattedSize() + "\n" +
                            "Путь: " + backup.getBackupFile().getPath());

        } catch (Exception e) {
            showError("Ошибка создания бэкапа", e.getMessage());
        }
    }



    private HBox createTableInfoPanel() {
        HBox tableInfoPanel = new HBox(10);
        tableInfoPanel.setPadding(new Insets(5, 0, 10, 0));

        Label currentTableLabel = new Label("Выбранная таблица: ");
        currentTableLabel.setStyle("-fx-font-weight: bold;");

        Label tableNameLabel = new Label("-");
        tableNameLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: blue;");

        Label rowCountLabel = new Label();
        rowCountLabel.setStyle("-fx-font-style: italic;");

        // Выбор таблицы
        tablesTableView.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSelection, newSelection) -> {
                    if (newSelection != null) {
                        tableNameLabel.setText(newSelection.getFullName());
                        rowCountLabel.setText("(" + newSelection.getRowCount() + " строк)");
                        loadTableColumns(newSelection);
                        showTableData(newSelection);
                    }
                });

        // Двойной клик по таблице
        tablesTableView.setRowFactory(tv -> {
            TableRow<TableInfo> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    TableInfo table = row.getItem();
                    tableNameLabel.setText(table.getFullName());
                    rowCountLabel.setText("(" + table.getRowCount() + " строк)");
                    loadTableColumns(table);
                    showTableData(table);
                }
            });
            return row;
        });

        tableInfoPanel.getChildren().addAll(currentTableLabel, tableNameLabel, rowCountLabel);
        return tableInfoPanel;
    }

    private void loadTables() {
        try {
            List<TableInfo> tables = tableService.getAllTables();

            // Фильтруем таблицы - исключаем saved_queries
            tables.removeIf(table -> table.getName().equalsIgnoreCase("saved_queries"));

            tablesList.setAll(tables);

            // Очищаем колонки и данные при обновлении
            columnsList.clear();
            dataList.clear();
            if (dataTableView != null) {
                dataTableView.getItems().clear();
                dataTableView.getColumns().clear();
            }

            if (!tables.isEmpty()) {
                // Автоматически выбираем первую таблицу (не saved_queries)
                for (TableInfo table : tables) {
                    if (!table.getName().equalsIgnoreCase("saved_queries")) {
                        tablesTableView.getSelectionModel().select(table);
                        break;
                    }
                }
            }

        } catch (Exception e) {
            if (isConnectionError(e)) {
                // Предлагаем переподключиться
                offerReconnect();
            } else {
                showError("Ошибка", e.getMessage());
            }
        }
    }

    private void offerReconnect() {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Нет соединения");
        alert.setHeaderText("Соединение с базой данных потеряно");
        alert.setContentText("Хотите попробовать переподключиться?");

        alert.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                reconnect();
            }
        });
    }

    private boolean isConnectionError(Exception e) {
        String message = e.getMessage().toLowerCase();
        return message.contains("connection") ||
                message.contains("соединение") ||
                message.contains("timeout") ||
                message.contains("network");
    }
    private void loadTableColumns(TableInfo table) {
        try {
            List<ColumnInfo> columns = table.getColumns();
            columnsList.setAll(columns);
        } catch (Exception e) {
            showError("Ошибка загрузки колонок", e.getMessage());
        }
    }

    private void addNewRow() {
        if (currentTable == null) {
            showWarning("Не выбрана таблица", "Пожалуйста, выберите таблицу");
            return;
        }

        Dialog<Map<String, Object>> dialog = new Dialog<>();
        dialog.setTitle("Добавление новой строки");
        dialog.setHeaderText("Добавить новую строку в таблицу: " + currentTable.getName());

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        // Получаем информацию о колонках
        List<ColumnInfo> columns = currentTable.getColumns();
        Map<String, TextField> fieldMap = new HashMap<>();
        Map<String, Tooltip> errorTooltips = new HashMap<>();

        int rowIndex = 0;
        for (ColumnInfo column : columns) {
            Label label = new Label(column.getName() + " (" + column.getType() + "):");
            boolean isRequired = !column.isNullable();

            if (isRequired) {
                label.setText(label.getText() + " *");
                label.setStyle("-fx-font-weight: bold;");
            }

            TextField field = new TextField();
            field.setPromptText("Введите значение для " + column.getName());

            if (column.getDefaultValue() != null && !column.getDefaultValue().isEmpty()) {
                field.setPromptText("По умолчанию: " + column.getDefaultValue());
            }

            // Создаем всплывающую подсказку для ошибок
            Tooltip errorTooltip = new Tooltip();
            errorTooltip.setStyle("-fx-background-color: #ffebee; -fx-text-fill: #c62828; -fx-font-size: 12px;");
            errorTooltip.setAutoHide(false);
            errorTooltip.setHideOnEscape(true);

            // Назначаем Tooltip для TextField
            Tooltip.install(field, errorTooltip);

            // Валидация при вводе
            field.textProperty().addListener((obs, oldVal, newVal) -> {
                ValidationResult validation = DataValidator.validateByColumnName(column.getName(), newVal, isRequired);
                if (!validation.isValid()) {
                    field.setStyle("-fx-border-color: red; -fx-border-width: 1px;");

                    // Устанавливаем текст всплывающей подсказки
                    errorTooltip.setText(validation.getMessage());
                    errorTooltip.show(field,
                            field.localToScreen(field.getBoundsInLocal()).getMaxX() + 5,
                            field.localToScreen(field.getBoundsInLocal()).getMinY());
                } else {
                    field.setStyle("");

                    // Скрываем всплывающую подсказку при валидном значении
                    errorTooltip.hide();
                }
            });

            // Скрываем Tooltip при фокусе на поле (чтобы не мешал вводу)
            field.focusedProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal) {
                    errorTooltip.hide();
                }
            });

            fieldMap.put(column.getName(), field);
            errorTooltips.put(column.getName(), errorTooltip);

            grid.add(label, 0, rowIndex);
            grid.add(field, 1, rowIndex);
            rowIndex++;
        }

        ScrollPane scrollPane = new ScrollPane(grid);
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefHeight(400);

        dialog.getDialogPane().setContent(scrollPane);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // Валидация перед сохранением
        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                Map<String, Object> newRow = new HashMap<>();
                boolean hasErrors = false;

                for (Map.Entry<String, TextField> entry : fieldMap.entrySet()) {
                    String columnName = entry.getKey();
                    String value = entry.getValue().getText().trim();
                    ColumnInfo column = currentColumnInfo.get(columnName);
                    boolean isRequired = column != null && !column.isNullable();

                    ValidationResult validation = DataValidator.validateByColumnName(columnName, value, isRequired);
                    if (!validation.isValid()) {
                        hasErrors = true;

                        // Показываем всплывающую подсказку при ошибке валидации
                        Tooltip tooltip = errorTooltips.get(columnName);
                        if (tooltip != null) {
                            tooltip.setText(validation.getMessage());
                            tooltip.show(entry.getValue(),
                                    entry.getValue().localToScreen(entry.getValue().getBoundsInLocal()).getMaxX() + 5,
                                    entry.getValue().localToScreen(entry.getValue().getBoundsInLocal()).getMinY());
                        }

                        // Добавляем красную рамку для поля с ошибкой
                        entry.getValue().setStyle("-fx-border-color: red; -fx-border-width: 1px;");
                    } else if (value.isEmpty() && isRequired) {
                        hasErrors = true;

                        // Показываем всплывающую подсказку для обязательных полей
                        Tooltip tooltip = errorTooltips.get(columnName);
                        if (tooltip != null) {
                            tooltip.setText("Обязательное поле не заполнено");
                            tooltip.show(entry.getValue(),
                                    entry.getValue().localToScreen(entry.getValue().getBoundsInLocal()).getMaxX() + 5,
                                    entry.getValue().localToScreen(entry.getValue().getBoundsInLocal()).getMinY());
                        }

                        // Добавляем красную рамку для обязательного поля
                        entry.getValue().setStyle("-fx-border-color: red; -fx-border-width: 1px;");
                    } else {
                        // Сбрасываем стиль если все ок
                        entry.getValue().setStyle("");
                    }

                    if (!value.isEmpty()) {
                        newRow.put(columnName, value);
                    }
                    // Для пустых необязательных полей ничего не добавляем
                }

                // Если есть ошибки валидации, возвращаем null чтобы диалог не закрывался
                if (hasErrors) {
                    return null;
                }

                return newRow;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(newRow -> {
            try {
                // Вставляем новую строку
                int result = tableService.insertRow(
                        currentTable.getSchema(),
                        currentTable.getName(),
                        newRow
                );

                if (result > 0) {
                    showInfo("Успех", "Новая строка успешно добавлена");
                    // Обновляем данные
                    showTableData(currentTable);
                }
            } catch (Exception e) {
                showError("Ошибка добавления строки", e.getMessage());
            }
        });
    }

    private void deleteSelectedRow() {
        if (currentTable == null) {
            showWarning("Не выбрана таблица", "Пожалуйста, выберите таблицу");
            return;
        }

        Map<String, Object> selectedRow = dataTableView.getSelectionModel().getSelectedItem();
        if (selectedRow == null) {
            showWarning("Не выбрана строка", "Пожалуйста, выберите строку для удаления");
            return;
        }

        // Создаем условия WHERE на основе первичных ключей
        Map<String, Object> whereConditions = new HashMap<>();
        for (String pk : currentPrimaryKeys) {
            if (selectedRow.containsKey(pk)) {
                whereConditions.put(pk, selectedRow.get(pk));
            }
        }

        // Если не нашли первичные ключи, используем все значения
        if (whereConditions.isEmpty()) {
            whereConditions.putAll(selectedRow);
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Подтверждение удаления");
        confirm.setHeaderText("Удаление строки");
        confirm.setContentText("Вы уверены, что хотите удалить выбранную строку?\n" +
                "Условия удаления: " + whereConditions);

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                try {
                    int result = tableService.deleteRow(
                            currentTable.getSchema(),
                            currentTable.getName(),
                            whereConditions
                    );

                    if (result > 0) {
                        showInfo("Успех", "Строка успешно удалена");
                        // Обновляем данные
                        showTableData(currentTable);
                    }
                } catch (Exception e) {
                    showError("Ошибка удаления строки", e.getMessage());
                }
            }
        });
    }

    private void saveAllChanges() {
        if (currentTable == null || dataList.isEmpty()) {
            showInfo("Нет данных", "Нет данных для сохранения");
            return;
        }

        System.out.println("=== Начало сохранения изменений ===");
        System.out.println("Таблица: " + currentTable.getFullName());
        System.out.println("Первичные ключи: " + currentPrimaryKeys);
        System.out.println("Количество строк: " + dataList.size());

        // Если нет первичных ключей, пытаемся определить их автоматически
        if (currentPrimaryKeys.isEmpty()) {
            System.out.println("ВНИМАНИЕ: currentPrimaryKeys пуст! Пытаемся определить PK...");

            // Пробуем найти колонки, которые выглядят как PK
            List<String> possiblePks = new ArrayList<>();
            for (ColumnInfo col : currentColumnInfo.values()) {
                String colName = col.getName().toLowerCase();
                if (col.isPrimaryKey() ||
                        colName.equals("id") ||
                        colName.endsWith("_id") ||
                        colName.equals("uuid") ||
                        colName.contains("key")) {
                    possiblePks.add(col.getName());
                    System.out.println("Возможный PK: " + col.getName() + " (primaryKey=" + col.isPrimaryKey() + ")");
                }
            }

            if (!possiblePks.isEmpty()) {
                System.out.println("Используем возможные PK: " + possiblePks);
                currentPrimaryKeys = possiblePks;
            } else {
                // Если не нашли, используем первую колонку как идентификатор
                if (!currentColumnInfo.isEmpty()) {
                    String firstCol = currentColumnInfo.keySet().iterator().next();
                    currentPrimaryKeys = Arrays.asList(firstCol);
                    System.out.println("Используем первую колонку как PK: " + firstCol);
                }
            }
        }

        int modifiedCount = 0;
        int successCount = 0;
        List<String> errors = new ArrayList<>();

        for (int i = 0; i < dataList.size(); i++) {
            Map<String, Object> row = dataList.get(i);

            if (row.containsKey("__modified") && (Boolean) row.get("__modified")) {
                modifiedCount++;

                System.out.println("\nОбработка строки " + i + " (изменена):");
                System.out.println("Данные строки: " + row);

                // Удаляем метку изменения
                row.remove("__modified");

                // Подготавливаем данные для обновления
                Map<String, Object> updateData = new HashMap<>();
                Map<String, Object> whereConditions = new HashMap<>();

                for (Map.Entry<String, Object> entry : row.entrySet()) {
                    String key = entry.getKey();
                    if (key.startsWith("__")) {
                        continue; // Пропускаем служебные поля
                    }

                    Object value = entry.getValue();

                    // Преобразуем пустые строки в null для nullable колонок
                    if (value instanceof String && ((String) value).isEmpty()) {
                        ColumnInfo columnInfo = currentColumnInfo.get(key);
                        if (columnInfo != null && columnInfo.isNullable()) {
                            value = null;
                        }
                    }

                    if (currentPrimaryKeys.contains(key)) {
                        whereConditions.put(key, value);
                        System.out.println("PK найдено: " + key + " = " + value);
                    } else {
                        updateData.put(key, value);
                    }
                }

                System.out.println("WHERE условия: " + whereConditions);
                System.out.println("Данные для UPDATE: " + updateData);

                // Если все еще нет WHERE условий, используем все колонки с уникальными значениями
                if (whereConditions.isEmpty()) {
                    System.out.println("WARNING: WHERE условия пусты! Используем все колонки...");

                    // Используем все не-null колонки как WHERE
                    for (Map.Entry<String, Object> entry : row.entrySet()) {
                        String key = entry.getKey();
                        if (!key.startsWith("__") && entry.getValue() != null) {
                            whereConditions.put(key, entry.getValue());
                        }
                    }

                    System.out.println("Новые WHERE условия: " + whereConditions);

                    // Если UPDATE данных пусты, значит все колонки - PK, что невозможно
                    if (updateData.isEmpty() && !whereConditions.isEmpty()) {
                        // Берем первую колонку из WHERE как PK для UPDATE
                        Map.Entry<String, Object> firstEntry = whereConditions.entrySet().iterator().next();
                        String firstKey = firstEntry.getKey();
                        Object firstValue = firstEntry.getValue();

                        // Убираем ее из WHERE
                        whereConditions.remove(firstKey);
                        // Добавляем ее в UPDATE (но с тем же значением - бесполезно)
                        updateData.put(firstKey, firstValue);

                        System.out.println("Адjusted: WHERE=" + whereConditions + ", UPDATE=" + updateData);
                    }
                }

                // Проверяем, что есть условия для WHERE
                if (whereConditions.isEmpty()) {
                    String errorMsg = "Строка " + i + ": невозможно определить условия для обновления";
                    System.out.println("ОШИБКА: " + errorMsg);
                    errors.add(errorMsg);
                    errors.add("  Доступные колонки: " + row.keySet());

                    // Восстанавливаем метку изменения
                    row.put("__modified", true);
                    continue;
                }

                // Проверяем, что все значения WHERE не null (или хотя бы одно)
                boolean allNullWhere = true;
                for (Object value : whereConditions.values()) {
                    if (value != null) {
                        allNullWhere = false;
                        break;
                    }
                }

                if (allNullWhere) {
                    errors.add("Строка " + i + ": все условия WHERE равны null");
                    row.put("__modified", true);
                    continue;
                }

                try {
                    // Вызываем обновление в БД
                    System.out.println("Вызов updateRow...");
                    int affectedRows = tableService.updateRow(
                            currentTable.getSchema(),
                            currentTable.getName(),
                            updateData,
                            whereConditions
                    );

                    System.out.println("Результат: обновлено " + affectedRows + " строк");

                    if (affectedRows > 0) {
                        successCount++;
                        // Убираем метку __modified
                        row.remove("__modified");
                    } else {
                        String errorMsg = "Строка " + i + " не найдена в БД по условиям: " + whereConditions;
                        System.out.println("ОШИБКА: " + errorMsg);
                        errors.add(errorMsg);

                        // Показываем SQL для отладки
                        errors.add("  SQL был бы: UPDATE " + currentTable.getFullName() +
                                " SET " + updateData + " WHERE " + whereConditions);

                        row.put("__modified", true);
                    }

                } catch (Exception e) {
                    String errorMsg = "Ошибка обновления строки " + i + " (" + whereConditions + "): " + e.getMessage();
                    System.out.println("ИСКЛЮЧЕНИЕ: " + errorMsg);
                    errors.add(errorMsg);
                    row.put("__modified", true);

                    // Детализация ошибки
                    e.printStackTrace();
                }
            }
        }

        System.out.println("\n=== Результаты сохранения ===");
        System.out.println("Изменено строк: " + modifiedCount);
        System.out.println("Успешно сохранено: " + successCount);
        System.out.println("Ошибок: " + errors.size());

        // Показываем результаты пользователю
        if (modifiedCount == 0) {
            showInfo("Нет изменений", "Нет изменений для сохранения");
        } else if (successCount == modifiedCount) {
            showInfo("Успех", "Все " + successCount + " изменений успешно сохранены в БД");
            dataTableView.refresh();
        } else {
            String message = "Сохранено " + successCount + " из " + modifiedCount + " изменений";
            if (!errors.isEmpty()) {
                message += "\n\nПервые ошибки:\n" + String.join("\n", errors.subList(0, Math.min(errors.size(), 5)));
                if (errors.size() > 5) {
                    message += "\n... и еще " + (errors.size() - 5) + " ошибок";
                }
            }
            showWarning("Частичный успех", message);
            dataTableView.refresh();
        }
    }

    private void showTableData(TableInfo table) {
        currentTable = table;
        currentColumnInfo.clear();

        try {


            // Сохраняем информацию о колонках для валидации
            List<ColumnInfo> columns = table.getColumns();
            for (ColumnInfo column : columns) {
                currentColumnInfo.put(column.getName(), column);
            }

            // Получаем первичные ключи таблицы
            currentPrimaryKeys = tableService.getPrimaryKeys(table.getSchema(), table.getName());

            // Очищаем старые данные и колонки
            dataList.clear();
            dataTableView.getItems().clear();
            dataTableView.getColumns().clear();
            dataTableView.setEditable(false);

            if (table == null) {
                return;
            }

            // Получаем все данные таблицы
            int limit = 1000;
            List<Map<String, Object>> data = tableService.getTableData(
                    table.getSchema(), table.getName(), limit, 0);

            if (data.isEmpty()) {
                showInfo("Информация", "Таблица '" + table.getName() + "' пуста");
                return;
            }

            dataTableView.setEditable(true);

            // Создаем редактируемые колонки с валидацией
            Map<String, Object> firstRow = data.get(0);
            for (String columnName : firstRow.keySet()) {
                ColumnInfo columnInfo = currentColumnInfo.get(columnName);
                TableColumn<Map<String, Object>, Object> column = createValidatingColumn(columnName, columnInfo);
                dataTableView.getColumns().add(column);
            }

            // Добавляем данные
            dataList.setAll(data);
            dataTableView.setItems(dataList);

            // Включаем выбор строк
            dataTableView.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);

            // Добавляем контекстное меню для валидации строк
            setupContextMenu();

        } catch (Exception e) {
            showError("Ошибка загрузки данных", e.getMessage());
        }
    }

    private void showCreateTableDialog() {
        Dialog<TableInfo> dialog = new Dialog<>();
        dialog.setTitle("Создание новой таблицы");
        dialog.setHeaderText("Введите параметры новой таблицы");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20, 150, 10, 10));

        TextField tableNameField = new TextField();
        tableNameField.setPromptText("Название таблицы");

        TextField schemaField = new TextField("public");
        schemaField.setPromptText("Схема");

        grid.add(new Label("Имя таблицы:"), 0, 0);
        grid.add(tableNameField, 1, 0);
        grid.add(new Label("Схема:"), 0, 1);
        grid.add(schemaField, 1, 1);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                TableInfo table = new TableInfo(tableNameField.getText());
                table.setSchema(schemaField.getText());

                // Добавляем ID колонку по умолчанию
                ColumnInfo idColumn = new ColumnInfo("id", "SERIAL");
                idColumn.setPrimaryKey(true);
                idColumn.setNullable(false);
                table.addColumn(idColumn);

                // Добавляем имя колонку
                ColumnInfo nameColumn = new ColumnInfo("name", "VARCHAR");
                nameColumn.setSize(100);
                nameColumn.setNullable(false);
                table.addColumn(nameColumn);

                return table;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(table -> {
            if (!table.getName().trim().isEmpty()) {
                try {
                    tableService.createTable(table);
                    loadTables();
                    showInfo("Успех", "Таблица '" + table.getName() + "' успешно создана");
                } catch (Exception e) {
                    showError("Ошибка создания таблицы", e.getMessage());
                }
            }
        });
    }

    private TableColumn<Map<String, Object>, Object> createValidatingColumn(String columnName, ColumnInfo columnInfo) {
        TableColumn<Map<String, Object>, Object> column = new TableColumn<>(columnName);

        // Устанавливаем фабрику ячеек с валидацией и Tooltip
        column.setCellFactory(param -> {
            ValidatingTableCell cell = new ValidatingTableCell(columnName, columnInfo);

            // Создаем информационный Tooltip для ячейки (аналогично методу addNewRow)
            Tooltip tooltip = new Tooltip();
            tooltip.setStyle("-fx-background-color: #f8f9fa; -fx-text-fill: #212529; -fx-font-size: 12px; -fx-font-family: 'Segoe UI', sans-serif;");
            tooltip.setAutoHide(true);
            tooltip.setHideOnEscape(true);

            // Формируем текст Tooltip (аналогично методу addNewRow)
            StringBuilder tipText = new StringBuilder();
            tipText.append("Колонка: ").append(columnName).append("\n");

            if (columnInfo != null) {
                tipText.append("Тип: ").append(columnInfo.getType()).append("\n");

                boolean isRequired = !columnInfo.isNullable();
                tipText.append("NULL: ").append(isRequired ? "Запрещено" : "Разрешено").append("\n");

                if (isRequired) {
                    tipText.append("Обязательное поле\n");
                }

                if (columnInfo.isPrimaryKey()) {
                    tipText.append("Первичный ключ\n");
                }

                if (columnInfo.getDefaultValue() != null && !columnInfo.getDefaultValue().isEmpty()) {
                    tipText.append("По умолчанию: ").append(columnInfo.getDefaultValue()).append("\n");
                }

                if (columnInfo.getSize() > 0) {
                    tipText.append("Макс. длина: ").append(columnInfo.getSize()).append("\n");
                }
            }

            tipText.append("\n✏️ Двойной клик для редактирования");
            tipText.append("\nEnter - сохранить, Esc - отмена");

            tooltip.setText(tipText.toString());

            // Устанавливаем Tooltip для ячейки (постоянный, не только при ошибках)
            Tooltip.install(cell, tooltip);

            return cell;
        });

        // Устанавливаем значение ячейки
        column.setCellValueFactory(param -> {
            Map<String, Object> row = param.getValue();
            Object value = row.get(columnName);
            return new javafx.beans.property.SimpleObjectProperty<>(value);
        });

        // Настройки колонки
        column.setPrefWidth(120);
        column.setMinWidth(80);
        column.setResizable(true);
        column.setSortable(true);
        column.setEditable(true); // Важно: делаем колонку редактируемой

        return column;
    }
    private void setupContextMenu() {
        // Контекстное меню для строк
        dataTableView.setRowFactory(tv -> {
            TableRow<Map<String, Object>> row = new TableRow<>();

            ContextMenu contextMenu = new ContextMenu();
            MenuItem validateRowItem = new MenuItem("Проверить строку");
            MenuItem fixErrorsItem = new MenuItem("Исправить ошибки...");
            MenuItem markValidItem = new MenuItem("Пометить как проверенную");

            validateRowItem.setOnAction(e -> validateSelectedRow());
            fixErrorsItem.setOnAction(e -> fixErrorsForSelectedRow());
            markValidItem.setOnAction(e -> markRowAsValid());

            contextMenu.getItems().addAll(validateRowItem, fixErrorsItem, new SeparatorMenuItem(), markValidItem);

            // Показываем меню только для строк с данными
            row.contextMenuProperty().bind(
                    javafx.beans.binding.Bindings.when(row.emptyProperty())
                            .then((ContextMenu) null)
                            .otherwise(contextMenu)
            );

            return row;
        });
    }

    private void validateSelectedRow() {
        Map<String, Object> selectedRow = dataTableView.getSelectionModel().getSelectedItem();
        if (selectedRow == null) {
            showWarning("Не выбрана строка", "Пожалуйста, выберите строку для проверки");
            return;
        }

        List<String> errors = new ArrayList<>();
        for (Map.Entry<String, Object> entry : selectedRow.entrySet()) {
            String columnName = entry.getKey();
            if (columnName.startsWith("__")) continue;

            ColumnInfo columnInfo = currentColumnInfo.get(columnName);
            boolean isRequired = columnInfo != null && !columnInfo.isNullable();
            String value = entry.getValue() != null ? entry.getValue().toString() : "";

            ValidationResult validation = DataValidator.validateByColumnName(columnName, value, isRequired);
            if (!validation.isValid()) {
                errors.add("• " + columnName + ": " + validation.getMessage());
            }
        }

        if (errors.isEmpty()) {
            showInfo("Валидация", "Строка корректна! Все поля соответствуют требованиям.");
        } else {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Ошибки валидации");
            alert.setHeaderText("Найдены ошибки в строке:");
            alert.setContentText(String.join("\n", errors));
            alert.showAndWait();
        }
    }

    private void fixErrorsForSelectedRow() {
        Map<String, Object> selectedRow = dataTableView.getSelectionModel().getSelectedItem();
        if (selectedRow == null) {
            showWarning("Не выбрана строка", "Пожалуйста, выберите строку для исправления");
            return;
        }

        // Создаем диалог для исправления ошибок
        Dialog<Map<String, Object>> dialog = new Dialog<>();
        dialog.setTitle("Исправление ошибок");
        dialog.setHeaderText("Исправьте ошибки в данных строки");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        Map<String, TextField> fieldMap = new HashMap<>();
        Map<String, Label> errorLabels = new HashMap<>();

        int rowIndex = 0;
        for (Map.Entry<String, Object> entry : selectedRow.entrySet()) {
            String columnName = entry.getKey();
            if (columnName.startsWith("__")) continue;

            Object value = entry.getValue();
            ColumnInfo columnInfo = currentColumnInfo.get(columnName);
            boolean isRequired = columnInfo != null && !columnInfo.isNullable();

            Label nameLabel = new Label(columnName + (isRequired ? " *" : ""));
            if (isRequired) {
                nameLabel.setStyle("-fx-font-weight: bold;");
            }

            TextField field = new TextField(value != null ? value.toString() : "");
            field.setPrefWidth(200);

            Label errorLabel = new Label();
            errorLabel.setStyle("-fx-text-fill: red; -fx-font-size: 10px;");

            // Валидация при вводе
            field.textProperty().addListener((obs, oldVal, newVal) -> {
                ValidationResult validation = DataValidator.validateByColumnName(columnName, newVal, isRequired);
                if (!validation.isValid()) {
                    errorLabel.setText(validation.getMessage());
                    field.setStyle("-fx-border-color: red; -fx-border-width: 1px;");
                } else {
                    errorLabel.setText("");
                    field.setStyle("");
                }
            });

            // Проверяем начальное значение
            String initialValue = field.getText();
            ValidationResult initialValidation = DataValidator.validateByColumnName(columnName, initialValue, isRequired);
            if (!initialValidation.isValid()) {
                errorLabel.setText(initialValidation.getMessage());
                field.setStyle("-fx-border-color: red; -fx-border-width: 1px;");
            }

            fieldMap.put(columnName, field);
            errorLabels.put(columnName, errorLabel);

            grid.add(nameLabel, 0, rowIndex);
            grid.add(field, 1, rowIndex);
            grid.add(errorLabel, 2, rowIndex);
            rowIndex++;
        }

        ScrollPane scrollPane = new ScrollPane(grid);
        scrollPane.setFitToWidth(true);
        scrollPane.setPrefHeight(400);

        dialog.getDialogPane().setContent(scrollPane);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // Валидируем перед сохранением
        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                Map<String, Object> fixedRow = new HashMap<>();
                List<String> errors = new ArrayList<>();

                for (Map.Entry<String, TextField> entry : fieldMap.entrySet()) {
                    String columnName = entry.getKey();
                    String value = entry.getValue().getText().trim();
                    ColumnInfo columnInfo = currentColumnInfo.get(columnName);
                    boolean isRequired = columnInfo != null && !columnInfo.isNullable();

                    ValidationResult validation = DataValidator.validateByColumnName(columnName, value, isRequired);
                    if (!validation.isValid()) {
                        errors.add("• " + columnName + ": " + validation.getMessage());
                    }

                    // Сохраняем значение (даже если пустое, но не требуется)
                    if (!value.isEmpty() || isRequired) {
                        fixedRow.put(columnName, value.isEmpty() ? null : value);
                    }
                }

                if (!errors.isEmpty()) {
                    Alert errorAlert = new Alert(Alert.AlertType.ERROR);
                    errorAlert.setTitle("Ошибки валидации");
                    errorAlert.setHeaderText("Не все ошибки исправлены:");
                    errorAlert.setContentText(String.join("\n", errors));
                    errorAlert.showAndWait();
                    return null;
                }

                return fixedRow;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(fixedData -> {
            // Обновляем строку в таблице
            selectedRow.clear();
            selectedRow.putAll(fixedData);
            selectedRow.put("__modified", true);
            dataTableView.refresh();
            showInfo("Успех", "Ошибки исправлены и строка помечена для сохранения");
        });
    }

    private void markRowAsValid() {
        Map<String, Object> selectedRow = dataTableView.getSelectionModel().getSelectedItem();
        if (selectedRow == null) {
            showWarning("Не выбрана строка", "Пожалуйста, выберите строку");
            return;
        }

        // Убираем подсветку ошибок
        dataTableView.refresh();
        showInfo("Строка проверена", "Строка помечена как проверенная");
    }

    private void dropSelectedTable() {
        TableInfo selectedTable = tablesTableView.getSelectionModel().getSelectedItem();
        if (selectedTable == null) {
            showWarning("Не выбрана таблица", "Пожалуйста, выберите таблицу для удаления");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Подтверждение удаления");
        confirm.setHeaderText("Удаление таблицы: " + selectedTable.getFullName());
        confirm.setContentText("Это действие нельзя отменить. Вы уверены?");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                try {
                    tableService.dropTable(selectedTable.getSchema(), selectedTable.getName());
                    loadTables();
                    showInfo("Успех", "Таблица успешно удалена");
                } catch (Exception e) {
                    showError("Ошибка удаления таблицы", e.getMessage());
                }
            }
        });
    }

    private void showAddColumnDialog() {
        TableInfo selectedTable = tablesTableView.getSelectionModel().getSelectedItem();
        if (selectedTable == null) {
            showWarning("Не выбрана таблица", "Пожалуйста, выберите таблицу");
            return;
        }

        Dialog<ColumnInfo> dialog = new Dialog<>();
        dialog.setTitle("Добавление колонки");
        dialog.setHeaderText("Добавить колонку в таблицу: " + selectedTable.getName());

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        TextField nameField = new TextField();
        nameField.setPromptText("Имя колонки");

        ComboBox<String> typeCombo = new ComboBox<>();
        typeCombo.getItems().addAll(
                "VARCHAR", "TEXT", "INTEGER", "BIGINT", "SMALLINT",
                "SERIAL", "BIGSERIAL", "DECIMAL", "NUMERIC", "REAL",
                "DOUBLE PRECISION", "BOOLEAN", "DATE", "TIMESTAMP", "TIME"
        );
        typeCombo.setValue("VARCHAR");

        TextField sizeField = new TextField();
        sizeField.setPromptText("Размер (для VARCHAR)");

        CheckBox nullableCheck = new CheckBox("Может быть NULL");
        nullableCheck.setSelected(true);

        CheckBox pkCheck = new CheckBox("Первичный ключ");

        TextField defaultValueField = new TextField();
        defaultValueField.setPromptText("Значение по умолчанию");

        grid.add(new Label("Имя колонки:"), 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(new Label("Тип данных:"), 0, 1);
        grid.add(typeCombo, 1, 1);
        grid.add(new Label("Размер:"), 0, 2);
        grid.add(sizeField, 1, 2);
        grid.add(new Label("По умолчанию:"), 0, 3);
        grid.add(defaultValueField, 1, 3);
        grid.add(nullableCheck, 1, 4);
        grid.add(pkCheck, 1, 5);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.setResultConverter(buttonType -> {
            if (buttonType == ButtonType.OK) {
                ColumnInfo column = new ColumnInfo();
                column.setName(nameField.getText());
                column.setType(typeCombo.getValue());

                if (!sizeField.getText().isEmpty()) {
                    try {
                        column.setSize(Integer.parseInt(sizeField.getText()));
                    } catch (NumberFormatException e) {
                        // Игнорируем
                    }
                }

                column.setNullable(nullableCheck.isSelected());
                column.setPrimaryKey(pkCheck.isSelected());

                if (!defaultValueField.getText().isEmpty()) {
                    column.setDefaultValue(defaultValueField.getText());
                }

                return column;
            }
            return null;
        });

        dialog.showAndWait().ifPresent(column -> {
            try {
                tableService.addColumn(selectedTable.getSchema(), selectedTable.getName(), column);
                loadTables(); // Перезагружаем для обновления
                showInfo("Успех", "Колонка '" + column.getName() + "' успешно добавлена");
            } catch (Exception e) {
                showError("Ошибка добавления колонки", e.getMessage());
            }
        });
    }

    private void dropSelectedColumn() {
        TableInfo selectedTable = tablesTableView.getSelectionModel().getSelectedItem();
        ColumnInfo selectedColumn = columnsTableView.getSelectionModel().getSelectedItem();

        if (selectedTable == null || selectedColumn == null) {
            showWarning("Не выбрано", "Пожалуйста, выберите таблицу и колонку");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Подтверждение удаления");
        confirm.setHeaderText("Удаление колонки: " + selectedColumn.getName());
        confirm.setContentText("Вы уверены?");

        confirm.showAndWait().ifPresent(response -> {
            if (response == ButtonType.OK) {
                try {
                    tableService.dropColumn(selectedTable.getSchema(), selectedTable.getName(),
                            selectedColumn.getName());
                    loadTables(); // Перезагружаем для обновления
                    showInfo("Успех", "Колонка успешно удалена");
                } catch (Exception e) {
                    showError("Ошибка удаления колонки", e.getMessage());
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