package com.github.everolfe.export;

import com.github.everolfe.model.TableInfo;
import java.util.ArrayList;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public class DataExporter {

    public enum ExportFormat {
        CSV, EXCEL, JSON, XML
    }

    public void exportData(List<Map<String, Object>> data,
                           TableInfo tableInfo,
                           ExportFormat format,
                           File outputFile) throws IOException {

        switch (format) {
            case CSV:
                exportToCSV(data, outputFile);
                break;
            case EXCEL:
                exportToExcel(data, tableInfo, outputFile);
                break;
            case JSON:
                exportToJSON(data, outputFile);
                break;
            case XML:
                exportToXML(data, tableInfo, outputFile);
                break;
            default:
                throw new IllegalArgumentException("Unsupported format: " + format);
        }
    }

    private void exportToCSV(List<Map<String, Object>> data, File outputFile) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(outputFile), StandardCharsets.UTF_8))) {

            if (!data.isEmpty()) {
                // Заголовки
                Map<String, Object> firstRow = data.get(0);
                writer.write(String.join(";", firstRow.keySet()));
                writer.newLine();

                // Данные
                for (Map<String, Object> row : data) {
                    List<String> values = new ArrayList<>();
                    for (Object value : row.values()) {
                        String strValue = formatValueForCSV(value);
                        values.add(strValue);
                    }
                    writer.write(String.join(";", values));
                    writer.newLine();
                }
            }
        }
    }

    /**
     * Экспорт в Excel (XLSX)
     */
    private void exportToExcel(List<Map<String, Object>> data,
                               TableInfo tableInfo,
                               File outputFile) throws IOException {

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet(tableInfo.getName());

            // Стили
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle dataStyle = createDataStyle(workbook);

            // Заголовки
            if (!data.isEmpty()) {
                Row headerRow = sheet.createRow(0);
                Map<String, Object> firstRow = data.get(0);
                int colIndex = 0;

                for (String columnName : firstRow.keySet()) {
                    Cell cell = headerRow.createCell(colIndex++);
                    cell.setCellValue(columnName);
                    cell.setCellStyle(headerStyle);

                    // Автоподгонка ширины
                    sheet.autoSizeColumn(colIndex - 1);
                }

                // Данные
                int rowIndex = 1;
                for (Map<String, Object> row : data) {
                    Row dataRow = sheet.createRow(rowIndex++);
                    colIndex = 0;

                    for (Object value : row.values()) {
                        Cell cell = dataRow.createCell(colIndex++);
                        setCellValue(cell, value);
                        cell.setCellStyle(dataStyle);
                    }
                }
            }

            // Сохраняем файл
            try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                workbook.write(fos);
            }
        }
    }

    /**
     * Экспорт в JSON
     */
    private void exportToJSON(List<Map<String, Object>> data, File outputFile) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(outputFile), StandardCharsets.UTF_8))) {

            writer.write("[");

            for (int i = 0; i < data.size(); i++) {
                Map<String, Object> row = data.get(i);
                writer.write("{");

                List<String> entries = new ArrayList<>();
                for (Map.Entry<String, Object> entry : row.entrySet()) {
                    String key = escapeJSON(entry.getKey());
                    String value = formatValueForJSON(entry.getValue());
                    entries.add("\"" + key + "\":" + value);
                }

                writer.write(String.join(",", entries));
                writer.write("}");

                if (i < data.size() - 1) {
                    writer.write(",");
                }
            }

            writer.write("]");
        }
    }

    /**
     * Экспорт в XML
     */
    private void exportToXML(List<Map<String, Object>> data,
                             TableInfo tableInfo,
                             File outputFile) throws IOException {

        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(outputFile), StandardCharsets.UTF_8))) {

            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
            writer.newLine();
            writer.write("<data table=\"" + escapeXML(tableInfo.getName()) + "\">");
            writer.newLine();

            for (Map<String, Object> row : data) {
                writer.write("  <row>");
                writer.newLine();

                for (Map.Entry<String, Object> entry : row.entrySet()) {
                    String tagName = entry.getKey().replaceAll("[^a-zA-Z0-9_]", "_");
                    String value = formatValueForXML(entry.getValue());

                    writer.write("    <" + tagName + ">" + value + "</" + tagName + ">");
                    writer.newLine();
                }

                writer.write("  </row>");
                writer.newLine();
            }

            writer.write("</data>");
        }
    }

    // Вспомогательные методы

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }

    private CellStyle createDataStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    private void setCellValue(Cell cell, Object value) {
        if (value == null) {
            cell.setCellValue("");
        } else if (value instanceof Number) {
            cell.setCellValue(((Number) value).doubleValue());
        } else if (value instanceof Boolean) {
            cell.setCellValue((Boolean) value);
        } else if (value instanceof java.util.Date) {
            CellStyle dateStyle = cell.getSheet().getWorkbook().createCellStyle();
            CreationHelper createHelper = cell.getSheet().getWorkbook().getCreationHelper();
            dateStyle.setDataFormat(createHelper.createDataFormat().getFormat("dd.mm.yyyy"));
            cell.setCellValue((java.util.Date) value);
            cell.setCellStyle(dateStyle);
        } else {
            cell.setCellValue(value.toString());
        }
    }

    private String formatValueForCSV(Object value) {
        if (value == null) {
            return "";
        }
        String strValue = value.toString();
        // Экранируем специальные символы
        strValue = strValue.replace("\"", "\"\"");
        if (strValue.contains(";") || strValue.contains("\"") || strValue.contains("\n")) {
            strValue = "\"" + strValue + "\"";
        }
        return strValue;
    }

    private String formatValueForJSON(Object value) {
        if (value == null) {
            return "null";
        } else if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        } else {
            return "\"" + escapeJSON(value.toString()) + "\"";
        }
    }

    private String formatValueForXML(Object value) {
        if (value == null) {
            return "";
        }
        return escapeXML(value.toString());
    }

    private String escapeJSON(String str) {
        return str.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private String escapeXML(String str) {
        return str.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    /**
     * Получить расширение файла для формата
     */
    public String getFileExtension(ExportFormat format) {
        switch (format) {
            case CSV: return ".csv";
            case EXCEL: return ".xlsx";
            case JSON: return ".json";
            case XML: return ".xml";
            default: return ".txt";
        }
    }

    /**
     * Получить описание формата для диалога выбора
     */
    public String getFormatDescription(ExportFormat format) {
        switch (format) {
            case CSV: return "CSV файлы (*.csv)";
            case EXCEL: return "Excel файлы (*.xlsx)";
            case JSON: return "JSON файлы (*.json)";
            case XML: return "XML файлы (*.xml)";
            default: return "Все файлы (*.*)";
        }
    }
}