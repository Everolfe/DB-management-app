package com.github.everolfe.service;

import com.github.everolfe.config.DatabaseConfig;
import com.github.everolfe.export.DataExporter;
import com.github.everolfe.model.TableInfo;

import java.io.File;
import java.util.List;
import java.util.Map;

public class ExportService {
    private DatabaseConfig config;
    private DataExporter exporter = new DataExporter();
    private TableService tableService;

    public ExportService(DatabaseConfig config) {
        this.config = config;
        this.tableService = new TableService(config);
    }
    /**
     * Экспорт данных таблицы
     */
    public void exportTableData(String schema, String tableName,
                                DataExporter.ExportFormat format,
                                File outputFile) {

        try {
            // Получаем данные таблицы
            List<Map<String, Object>> data = tableService.getTableData(schema, tableName, 10000, 0);

            // Получаем информацию о таблице
            TableInfo tableInfo = new TableInfo(tableName);
            tableInfo.setSchema(schema);

            // Экспортируем
            exporter.exportData(data, tableInfo, format, outputFile);

        } catch (Exception e) {
            throw new RuntimeException("Failed to export table data: " + e.getMessage(), e);
        }
    }

    /**
     * Экспорт результатов запроса
     */
    public void exportQueryResults(List<Map<String, Object>> results,
                                   String queryName,
                                   DataExporter.ExportFormat format,
                                   File outputFile) {

        try {
            TableInfo dummyTable = new TableInfo(queryName.replaceAll("[^a-zA-Z0-9_]", "_"));
            dummyTable.setSchema("query_results");

            exporter.exportData(results, dummyTable, format, outputFile);

        } catch (Exception e) {
            throw new RuntimeException("Failed to export query results: " + e.getMessage(), e);
        }
    }

    /**
     * Экспорт структуры таблицы (DDL)
     */
    public void exportTableStructure(String schema, String tableName,
                                     File outputFile) {

        try {
            // Получаем информацию о таблице
            TableInfo table = getTableInfo(schema, tableName);

            // Генерируем DDL
            String ddl = generateDDL(table);

            // Сохраняем в файл
            java.nio.file.Files.write(outputFile.toPath(), ddl.getBytes());

        } catch (Exception e) {
            throw new RuntimeException("Failed to export table structure: " + e.getMessage(), e);
        }
    }

    private TableInfo getTableInfo(String schema, String tableName) {
        List<TableInfo> tables = tableService.getAllTables();
        return tables.stream()
                .filter(t -> t.getSchema().equals(schema) && t.getName().equals(tableName))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("Table not found"));
    }

    private String generateDDL(TableInfo table) {
        StringBuilder ddl = new StringBuilder();

        ddl.append("-- DDL for table: ").append(table.getFullName()).append("\n");
        ddl.append("-- Generated: ").append(new java.util.Date()).append("\n\n");

        ddl.append("CREATE TABLE ").append(table.getFullName()).append(" (\n");

        for (int i = 0; i < table.getColumns().size(); i++) {
            var column = table.getColumns().get(i);
            ddl.append("    ").append(column.getName()).append(" ").append(column.getType());

            if (column.getSize() > 0 && !column.getType().toLowerCase().contains("text")) {
                ddl.append("(").append(column.getSize()).append(")");
            }

            if (!column.isNullable()) {
                ddl.append(" NOT NULL");
            }

            if (column.getDefaultValue() != null && !column.getDefaultValue().isEmpty()) {
                ddl.append(" DEFAULT ").append(column.getDefaultValue());
            }

            if (i < table.getColumns().size() - 1) {
                ddl.append(",");
            }

            ddl.append("\n");
        }

        ddl.append(");\n");

        return ddl.toString();
    }
    public String getFileExtension(DataExporter.ExportFormat format) {
        return exporter.getFileExtension(format);
    }

    /**
     * Получить описание формата для диалога выбора
     */
    public String getFormatDescription(DataExporter.ExportFormat format) {
        return exporter.getFormatDescription(format);
    }

    /**
     * Получить все доступные форматы
     */
    public DataExporter.ExportFormat[] getAvailableFormats() {
        return DataExporter.ExportFormat.values();
    }
}