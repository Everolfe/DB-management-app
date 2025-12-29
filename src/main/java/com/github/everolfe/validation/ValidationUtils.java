package com.github.everolfe.validation;

import com.github.everolfe.model.ColumnInfo;
import javafx.scene.control.Alert;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.paint.Color;

import java.util.Map;

public class ValidationUtils {

    /**
     * Подсветка ячейки с ошибкой
     */
    public static void highlightErrorCell(TableCell<?, ?> cell, String errorMessage) {
        cell.setStyle("-fx-background-color: #ffe6e6; -fx-border-color: #ff9999;");
        cell.setTextFill(Color.RED);

        if (cell.getTooltip() == null) {
            javafx.scene.control.Tooltip tooltip = new javafx.scene.control.Tooltip(errorMessage);
            cell.setTooltip(tooltip);
        }
    }

    /**
     * Сброс подсветки ячейки
     */
    public static void resetCellStyle(TableCell<?, ?> cell) {
        cell.setStyle("");
        cell.setTextFill(Color.BLACK);
        cell.setTooltip(null);
    }

    /**
     * Проверка всей строки
     */
    public static boolean validateRow(Map<String, Object> row, Map<String, ColumnInfo> columnInfo) {
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            String columnName = entry.getKey();
            if (columnName.startsWith("__")) continue;

            ColumnInfo info = columnInfo.get(columnName);
            if (info != null) {
                boolean isRequired = !info.isNullable();
                String value = entry.getValue() != null ? entry.getValue().toString() : "";

                ValidationResult result = DataValidator.validateByColumnName(columnName, value, isRequired);
                if (!result.isValid()) {
                    return false;
                }
            }
        }
        return true;
    }
}