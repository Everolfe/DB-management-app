package com.github.everolfe.validation;

import com.github.everolfe.model.ColumnInfo;
import javafx.scene.control.*;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import java.util.Map;

public class ValidatingTableCell extends TextFieldTableCell<Map<String, Object>, Object> {
    private final String columnName;
    private final ColumnInfo columnInfo;
    private TextField textField;
    private Tooltip errorTooltip; // Добавляем поле для хранения Tooltip ошибки

    public ValidatingTableCell(String columnName, ColumnInfo columnInfo) {
        super(new StringConverter<Object>() {
            @Override
            public String toString(Object object) {
                return object != null ? object.toString() : "";
            }

            @Override
            public Object fromString(String string) {
                return string;
            }
        });

        this.columnName = columnName;
        this.columnInfo = columnInfo;
    }

    @Override
    public void startEdit() {
        super.startEdit();

        if (isEditing()) {
            textField = (TextField) getGraphic();
            if (textField != null) {
                // Создаем Tooltip для ошибок (как в addNewRow)
                errorTooltip = new Tooltip();
                errorTooltip.setStyle("-fx-background-color: #ffebee; -fx-text-fill: #c62828; -fx-font-size: 12px;");
                errorTooltip.setAutoHide(false);
                errorTooltip.setHideOnEscape(true);

                // Назначаем Tooltip для TextField
                Tooltip.install(textField, errorTooltip);

                // Валидация в реальном времени при вводе
                textField.textProperty().addListener((obs, oldValue, newValue) -> {
                    ValidationResult validation = DataValidator.validateByColumnName(
                            columnName,
                            newValue,
                            columnInfo != null && !columnInfo.isNullable()
                    );

                    if (!validation.isValid()) {
                        textField.setStyle("-fx-border-color: red; -fx-border-width: 1px;");

                        // Устанавливаем текст всплывающей подсказки (как в addNewRow)
                        errorTooltip.setText(validation.getMessage());
                        errorTooltip.show(textField,
                                textField.localToScreen(textField.getBoundsInLocal()).getMaxX() + 5,
                                textField.localToScreen(textField.getBoundsInLocal()).getMinY());
                    } else {
                        textField.setStyle("");

                        // Скрываем всплывающую подсказку при валидном значении
                        errorTooltip.hide();
                    }
                });

                // Скрываем Tooltip при фокусе на поле (чтобы не мешал вводу)
                textField.focusedProperty().addListener((obs, oldVal, newVal) -> {
                    if (newVal) {
                        errorTooltip.hide();
                    }
                });
            }
        }
    }

    @Override
    public void commitEdit(Object newValue) {
        String valueStr = newValue != null ? newValue.toString() : "";
        boolean isRequired = columnInfo != null && !columnInfo.isNullable();

        ValidationResult validation = DataValidator.validateByColumnName(
                columnName,
                valueStr,
                isRequired
        );

        if (!validation.isValid()) {
            showErrorAlert(validation.getMessage());
            cancelEdit();
            return;
        }

        // Проверка на обязательное поле (как в addNewRow)
        if (valueStr.isEmpty() && isRequired) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Ошибка валидации");
            alert.setHeaderText("Обязательное поле не заполнено");
            alert.setContentText("Поле '" + columnName + "' является обязательным");
            alert.showAndWait();
            cancelEdit();
            return;
        }

        // Получаем строку и старое значение
        Map<String, Object> row = getTableView().getItems().get(getIndex());
        Object oldValue = row.get(columnName);

        System.out.println("[ValidatingTableCell.commitEdit] Колонка: " + columnName);
        System.out.println("  Старое значение: " + oldValue);
        System.out.println("  Новое значение: " + newValue);

        // Проверяем, действительно ли значение изменилось
        String oldStr = oldValue != null ? oldValue.toString() : "";
        String newStr = newValue != null ? newValue.toString() : "";

        if (oldStr.equals(newStr)) {
            System.out.println("  Значение не изменилось, пропускаем");
            cancelEdit();
            return;
        }

        // Фиксируем изменение в строке данных
        if (valueStr.isEmpty() && !isRequired) {
            // Для пустых необязательных полей ничего не добавляем (как в addNewRow)
            row.put(columnName, null);
        } else {
            row.put(columnName, newValue);
        }

        // Помечаем строку как измененную
        row.put("__modified", true);

        System.out.println("  Значение обновлено, строка помечена как измененная");

        // Обновляем отображение
        updateItem(newValue, false);

        // Фиксируем редактирование в TableView
        super.commitEdit(newValue);

        // Обновляем всю строку в TableView
        getTableView().refresh();
    }

    @Override
    public void updateItem(Object item, boolean empty) {
        super.updateItem(item, empty);

        if (!empty && item != null) {
            String value = item.toString();
            boolean isRequired = columnInfo != null && !columnInfo.isNullable();

            // Проверяем валидность существующих данных
            ValidationResult validation = DataValidator.validateByColumnName(
                    columnName,
                    value,
                    isRequired
            );

            if (!validation.isValid() || (value.isEmpty() && isRequired)) {
                // Подсвечиваем невалидные данные красным
                setTextFill(Color.RED);
                setStyle("-fx-background-color: #ffe6e6; -fx-border-color: #ff9999;");

                // Создаем Tooltip для ошибки
                Tooltip errorTip = new Tooltip();
                errorTip.setStyle("-fx-background-color: #ffebee; -fx-text-fill: #c62828; -fx-font-size: 12px;");
                errorTip.setText(validation.getMessage());
                setTooltip(errorTip);

                // Добавляем иконку ошибки
                if (getGraphic() == null) {
                    Label errorIcon = new Label("⚠");
                    errorIcon.setStyle("-fx-text-fill: red; -fx-font-weight: bold;");
                    errorIcon.setTooltip(errorTip);
                    setGraphic(errorIcon);
                }
            } else {
                setTextFill(Color.BLACK);
                setStyle("");
                setTooltip(null);
                setGraphic(null);
            }
        } else {
            setTextFill(Color.BLACK);
            setStyle("");
            setTooltip(null);
            setGraphic(null);
        }
    }

    private void showErrorAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка валидации");
        alert.setHeaderText("Некорректное значение");
        alert.setContentText(message);
        alert.showAndWait();
    }
}
