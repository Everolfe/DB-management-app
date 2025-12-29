package com.github.everolfe.model;

public class ColumnInfo {
    private String name;
    private String type;
    private int size;
    private boolean nullable = true;
    private boolean primaryKey = false;
    private boolean autoIncrement = false;
    private String defaultValue;

    public ColumnInfo() {}

    public ColumnInfo(String name, String type) {
        this.name = name;
        this.type = type;
    }

    // Геттеры и сеттеры
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }

    public boolean isNullable() { return nullable; }
    public void setNullable(boolean nullable) { this.nullable = nullable; }

    public boolean isPrimaryKey() { return primaryKey; }
    public void setPrimaryKey(boolean primaryKey) { this.primaryKey = primaryKey; }

    public boolean isAutoIncrement() { return autoIncrement; }
    public void setAutoIncrement(boolean autoIncrement) { this.autoIncrement = autoIncrement; }

    public String getDefaultValue() { return defaultValue; }
    public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue; }

    public String getDefinition() {
        StringBuilder definition = new StringBuilder(name + " " + type.toUpperCase());

        if (size > 0 && !type.toLowerCase().contains("text")) {
            definition.append("(").append(size).append(")");
        }

        if (!nullable) {
            definition.append(" NOT NULL");
        }

        if (defaultValue != null && !defaultValue.isEmpty()) {
            definition.append(" DEFAULT ").append(defaultValue);
        }

        if (primaryKey) {
            definition.append(" PRIMARY KEY");
        }

        return definition.toString();
    }

    @Override
    public String toString() {
        return name + " (" + type + ")";
    }
}