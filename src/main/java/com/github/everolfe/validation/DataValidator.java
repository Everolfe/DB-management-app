package com.github.everolfe.validation;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

public class DataValidator {

    // Регулярные выражения
    private static final Pattern NAME_PATTERN = Pattern.compile("^[А-ЯЁA-Z][а-яёa-z]+(-[А-ЯЁA-Z][а-яёa-z]+)*$");
    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+375\\d{9}$");
    private static final Pattern RESULT_PATTERN = Pattern.compile("^\\d+:\\d+$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@(gmail\\.com|mail\\.ru|yandex\\.ru|yahoo\\.com|outlook\\.com)$");

    // Обновленные регулярные выражения
    private static final Pattern JOB_TITLE_PATTERN = Pattern.compile("^[А-ЯЁA-Z][А-ЯЁа-яёA-Za-z\\s-]+$");
    private static final Pattern DEPARTMENT_PATTERN = Pattern.compile("^[А-ЯЁA-Z][А-ЯЁа-яёA-Za-z\\s-]+$");
    private static final Pattern OPPONENT_PATTERN = Pattern.compile("^[А-ЯЁA-Z][А-ЯЁа-яёA-Za-z\\s-]+$");

    // Множества допустимых значений
    private static final Set<String> LICENCE_VALUES = Set.of("A", "B", "C", "PRO");
    private static final Set<String> CONTRACT_STATUS_VALUES = Set.of("действующий", "продлен");
    private static final Set<String> CONTRACT_TYPE_VALUES = Set.of("основной", "молодежный", "пробный", "новичка", "односторонний", "двусторонний");
    private static final Set<String> EMPLOYMENT_TYPE_VALUES = Set.of("полная", "неполная", "частичная");
    private static final Set<String> VENUE_VALUES = Set.of("дома", "выезд");
    private static final Set<String> MATCH_STATUS_VALUES = Set.of("завершен", "перенесен", "предстоящий");
    private static final Set<String> POSITION_VALUES = Set.of("нападающий", "защитник", "вратарь");
    private static final Set<String> PLAYER_STATUS_VALUES = Set.of("основной", "запасной", "травмирован");

    /**
     * Валидация имени/фамилии/отчества/гражданства/национальности
     */
    public static ValidationResult validateNameField(String fieldName, String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error(fieldName + " не может быть пустым");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim();

        // Проверяем на наличие пробелов
        if (trimmed.contains(" ")) {
            return ValidationResult.error(fieldName + " не должен содержать пробелов");
        }

        // Проверяем формат
        if (!NAME_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.error(fieldName + " должен начинаться с заглавной буквы, содержать только буквы и дефисы");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация даты
     */
    public static ValidationResult validateDate(String fieldName, String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error(fieldName + " не может быть пустой");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim();

        // Проверяем формат
        if (!DATE_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.error(fieldName + " должна быть в формате ГГГГ-ММ-ДД");
        }

        try {
            LocalDate date = LocalDate.parse(trimmed);

            // Для некоторых полей запрещаем будущую дату
            String lowerFieldName = fieldName.toLowerCase();
            if (lowerFieldName.contains("birth") || lowerFieldName.contains("signing")) {
                if (date.isAfter(LocalDate.now())) {
                    return ValidationResult.error(fieldName + " не может быть будущей датой");
                }
            }
            // Для match_date и expiration_date дата может быть в будущем
        } catch (DateTimeParseException e) {
            return ValidationResult.error(fieldName + " содержит недопустимую дату");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация должности (наличие слова "тренер")
     */
    public static ValidationResult validatePost(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Должность не может быть пустой");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim().toLowerCase();

        if (!trimmed.contains("тренер")) {
            return ValidationResult.error("Должность должна содержать слово 'тренер'");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация лицензии
     */
    public static ValidationResult validateLicence(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Лицензия не может быть пустой");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim().toUpperCase();

        if (!LICENCE_VALUES.contains(trimmed)) {
            return ValidationResult.error("Лицензия должна быть: A, B, C или PRO");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация стажа
     */
    public static ValidationResult validateExperienceYears(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Стаж не может быть пустым");
            }
            return ValidationResult.valid();
        }

        try {
            int years = Integer.parseInt(value.trim());
            if (years < 0 || years > 50) {
                return ValidationResult.error("Стаж должен быть от 0 до 50 лет");
            }
        } catch (NumberFormatException e) {
            return ValidationResult.error("Стаж должен быть целым числом");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация числового поля (больше 0)
     */
    public static ValidationResult validatePositiveNumber(String fieldName, String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error(fieldName + " не может быть пустым");
            }
            return ValidationResult.valid();
        }

        try {
            double number = Double.parseDouble(value.trim());
            if (number <= 0) {
                return ValidationResult.error(fieldName + " должен быть больше 0");
            }
        } catch (NumberFormatException e) {
            return ValidationResult.error(fieldName + " должен быть числом");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация статуса контракта
     */
    public static ValidationResult validateContractStatus(String value, boolean isRequired) {
        return validateFromSet("Статус контракта", value, isRequired, CONTRACT_STATUS_VALUES);
    }

    /**
     * Валидация типа контракта
     */
    public static ValidationResult validateContractType(String value, boolean isRequired) {
        return validateFromSet("Тип контракта", value, isRequired, CONTRACT_TYPE_VALUES);
    }

    /**
     * Валидация ID (положительное число)
     */
    public static ValidationResult validateId(String fieldName, String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error(fieldName + " не может быть пустым");
            }
            return ValidationResult.valid();
        }

        try {
            int id = Integer.parseInt(value.trim());
            if (id <= 0) {
                return ValidationResult.error(fieldName + " должен быть положительным числом");
            }
        } catch (NumberFormatException e) {
            return ValidationResult.error(fieldName + " должен быть целым числом");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация номера телефона
     */
    public static ValidationResult validatePhoneNumber(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Номер телефона не может быть пустым");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim();

        if (!PHONE_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.error("Номер телефона должен быть в формате +375XXXXXXXXX (9 цифр после +375)");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация должности (job_title)
     */
    public static ValidationResult validateJobTitle(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Должность не может быть пустой");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim();

        // Допустимы: буквы (русские и английские), пробелы, дефисы
        // Должно начинаться с заглавной буквы
        if (!JOB_TITLE_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.error("Должность должна начинаться с заглавной буквы и может содержать только буквы, пробелы и дефисы");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация отдела (department)
     */
    public static ValidationResult validateDepartment(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Отдел не может быть пустым");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim();

        // Допустимы: буквы (русские и английские), пробелы, дефисы
        // Должно начинаться с заглавной буквы
        if (!DEPARTMENT_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.error("Отдел должен начинаться с заглавной буквы и может содержать только буквы, пробелы и дефисы");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация типа занятости
     */
    public static ValidationResult validateEmploymentType(String value, boolean isRequired) {
        return validateFromSet("Тип занятости", value, isRequired, EMPLOYMENT_TYPE_VALUES);
    }

    /**
     * Валидация email
     */
    public static ValidationResult validateEmail(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Email не может быть пустым");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim().toLowerCase();

        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.error("Email должен заканчиваться на @gmail.com, @mail.ru или другой допустимый домен");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация оппонента (каждое слово с заглавной буквы, допускаются пробелы и дефисы)
     */
    public static ValidationResult validateOpponent(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Оппонент не может быть пустым");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim();

        // Допустимы: буквы (русские и английские), пробелы, дефисы
        // Должно начинаться с заглавной буквы
        if (!OPPONENT_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.error("Название оппонента должно начинаться с заглавной буквы и может содержать только буквы, пробелы и дефисы");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация места проведения
     */
    public static ValidationResult validateVenue(String value, boolean isRequired) {
        return validateFromSet("Место проведения", value, isRequired, VENUE_VALUES);
    }

    /**
     * Валидация результата (формат число:число)
     */
    public static ValidationResult validateResult(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Результат не может быть пустым");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim();

        if (!RESULT_PATTERN.matcher(trimmed).matches()) {
            return ValidationResult.error("Результат должен быть в формате число:число (например, 3:2)");
        }

        // Проверяем, что числа неотрицательные
        String[] parts = trimmed.split(":");
        try {
            int first = Integer.parseInt(parts[0]);
            int second = Integer.parseInt(parts[1]);
            if (first < 0 || second < 0) {
                return ValidationResult.error("Результат должен содержать неотрицательные числа");
            }
        } catch (NumberFormatException e) {
            return ValidationResult.error("Результат должен содержать только числа");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация статуса матча
     */
    public static ValidationResult validateMatchStatus(String value, boolean isRequired) {
        return validateFromSet("Статус матча", value, isRequired, MATCH_STATUS_VALUES);
    }

    /**
     * Валидация названия турнира
     */
    public static ValidationResult validateTournamentName(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Название турнира не может быть пустым");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim();

        // Проверяем специальные значения
        if (trimmed.equals("КХЛ") || trimmed.equals("Товарищеский матч")) {
            return ValidationResult.valid();
        }

        // Проверяем, начинается ли с "Кубок"
        if (trimmed.startsWith("Кубок")) {
            return ValidationResult.valid();
        }

        return ValidationResult.error("Название турнира должно быть 'КХЛ', 'Товарищеский матч' или начинаться с 'Кубок'");
    }

    /**
     * Валидация позиции игрока
     */
    public static ValidationResult validatePosition(String value, boolean isRequired) {
        return validateFromSet("Позиция игрока", value, isRequired, POSITION_VALUES);
    }

    /**
     * Валидация статуса игрока
     */
    public static ValidationResult validatePlayerStatus(String value, boolean isRequired) {
        return validateFromSet("Статус игрока", value, isRequired, PLAYER_STATUS_VALUES);
    }

    /**
     * Валидация номера на футболке
     */
    public static ValidationResult validateJerseyNumber(String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error("Номер на футболке не может быть пустым");
            }
            return ValidationResult.valid();
        }

        try {
            int number = Integer.parseInt(value.trim());
            if (number < 0 || number > 99) {
                return ValidationResult.error("Номер на футболке должен быть от 0 до 99");
            }
        } catch (NumberFormatException e) {
            return ValidationResult.error("Номер на футболке должен быть целым числом");
        }

        return ValidationResult.valid();
    }

    /**
     * Валидация статистических данных (голы, передачи и т.д.)
     */
    public static ValidationResult validateStats(String fieldName, String value, boolean isRequired) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error(fieldName + " не может быть пустым");
            }
            return ValidationResult.valid();
        }

        try {
            int stat = Integer.parseInt(value.trim());
            if (stat < 0) {
                return ValidationResult.error(fieldName + " должен быть неотрицательным числом");
            }
        } catch (NumberFormatException e) {
            return ValidationResult.error(fieldName + " должен быть целым числом");
        }

        return ValidationResult.valid();
    }

    /**
     * Общий метод для валидации значений из множества
     */
    private static ValidationResult validateFromSet(String fieldName, String value, boolean isRequired, Set<String> allowedValues) {
        if (value == null || value.trim().isEmpty()) {
            if (isRequired) {
                return ValidationResult.error(fieldName + " не может быть пустым");
            }
            return ValidationResult.valid();
        }

        String trimmed = value.trim().toLowerCase();

        if (!allowedValues.contains(trimmed)) {
            return ValidationResult.error(fieldName + " должен быть одним из: " + String.join(", ", allowedValues));
        }

        return ValidationResult.valid();
    }

    /**
     * Универсальный метод валидации на основе имени колонки
     */
    public static ValidationResult validateByColumnName(String columnName, String value, boolean isRequired) {
        String lowerColumnName = columnName.toLowerCase().trim();

        // 1) Имена, фамилии, отчества, гражданство, национальность
        if (lowerColumnName.contains("last_name") || lowerColumnName.contains("first_name") ||
                lowerColumnName.contains("middle_name") || lowerColumnName.contains("citizenship") ||
                lowerColumnName.contains("nationality")) {
            String fieldName = getFieldName(lowerColumnName);
            return validateNameField(fieldName, value, isRequired);
        }

        // 2) Даты
        if (lowerColumnName.contains("birth_date") || lowerColumnName.contains("signing_date") ||
                lowerColumnName.contains("expiration_date") || lowerColumnName.contains("match_date") ||
                lowerColumnName.endsWith("_date")) {
            String fieldName = getFieldName(lowerColumnName);
            return validateDate(fieldName, value, isRequired);
        }

        // 3) Должность (тренер)
        if (lowerColumnName.contains("post") && !lowerColumnName.contains("player")) {
            return validatePost(value, isRequired);
        }

        // 4) Лицензия
        if (lowerColumnName.contains("licence") || lowerColumnName.contains("license")) {
            return validateLicence(value, isRequired);
        }

        // 5) Стаж
        if (lowerColumnName.contains("experience_years") || lowerColumnName.contains("experience")) {
            return validateExperienceYears(value, isRequired);
        }

        // 6) Бонусы и зарплата
        if (lowerColumnName.contains("bonuses") || lowerColumnName.contains("salary")) {
            String fieldName = getFieldName(lowerColumnName);
            return validatePositiveNumber(fieldName, value, isRequired);
        }

        // 7) Статус контракта
        if (lowerColumnName.contains("contract_status")) {
            return validateContractStatus(value, isRequired);
        }

        // 8) Тип контракта
        if (lowerColumnName.contains("contract_type")) {
            return validateContractType(value, isRequired);
        }

        // 9) ID поля
        if (lowerColumnName.contains("id") || lowerColumnName.endsWith("_id")) {
            String fieldName = getFieldName(lowerColumnName);
            return validateId(fieldName, value, isRequired);
        }

        // 10) Телефон
        if (lowerColumnName.contains("phone_number") || lowerColumnName.contains("phone")) {
            return validatePhoneNumber(value, isRequired);
        }

        // 11) Отдел
        if (lowerColumnName.contains("departament") || lowerColumnName.contains("department")) {
            return validateDepartment(value, isRequired);
        }

        // 12) Должность (job_title)
        if (lowerColumnName.contains("job_title") || lowerColumnName.contains("job_titie")) {
            return validateJobTitle(value, isRequired);
        }

        // 13) Тип занятости
        if (lowerColumnName.contains("employment_type")) {
            return validateEmploymentType(value, isRequired);
        }

        // 14) Email
        if (lowerColumnName.contains("email")) {
            return validateEmail(value, isRequired);
        }

        // 15) Оппонент
        if (lowerColumnName.contains("opponent")) {
            return validateOpponent(value, isRequired);
        }

        // 16) Место проведения
        if (lowerColumnName.contains("venue")) {
            return validateVenue(value, isRequired);
        }

        // 17) Результат
        if (lowerColumnName.contains("result")) {
            return validateResult(value, isRequired);
        }

        // 18) Статус матча
        if (lowerColumnName.contains("match_status")) {
            return validateMatchStatus(value, isRequired);
        }

        // 19) Название турнира
        if (lowerColumnName.contains("tournament_name")) {
            return validateTournamentName(value, isRequired);
        }

        // 20) Позиция игрока
        if (lowerColumnName.contains("position") && lowerColumnName.contains("player")) {
            return validatePosition(value, isRequired);
        }

        // 21) Статус игрока
        if (lowerColumnName.contains("player_status")) {
            return validatePlayerStatus(value, isRequired);
        }

        // 22) Номер на футболке
        if (lowerColumnName.contains("jersey_number") || lowerColumnName.contains("jersey")) {
            return validateJerseyNumber(value, isRequired);
        }

        // 23) Статистика (голы, передачи и т.д.)
        if (lowerColumnName.contains("goals") || lowerColumnName.contains("assists") ||
                lowerColumnName.contains("shots_on_goal") || lowerColumnName.contains("blocked_shots")) {
            String fieldName = getFieldName(lowerColumnName);
            return validateStats(fieldName, value, isRequired);
        }

        // Для остальных полей проверяем только обязательность
        if (isRequired && (value == null || value.trim().isEmpty())) {
            return ValidationResult.error("Поле '" + columnName + "' обязательно для заполнения");
        }

        return ValidationResult.valid();
    }

    /**
     * Получение читаемого имени поля
     */
    private static String getFieldName(String columnName) {
        // Преобразуем snake_case в читаемый формат
        String[] words = columnName.split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (!word.isEmpty()) {
                result.append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1))
                        .append(" ");
            }
        }
        return result.toString().trim();
    }
}