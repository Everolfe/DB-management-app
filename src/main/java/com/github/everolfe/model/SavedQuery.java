package com.github.everolfe.model;

import java.sql.Timestamp;

public class SavedQuery {
    private Long id;
    private String name;
    private String category;
    private String sqlText; // Изменено на sqlText
    private String description;
    private boolean isLabQuery;
    private String tableName;
    private Timestamp createdAt;

    // Конструкторы
    public SavedQuery() {}

    public SavedQuery(String name, String sqlText) {
        this.name = name;
        this.sqlText = sqlText;
        this.category = "Пользовательский";
        this.isLabQuery = false;
    }

    // Геттеры и сеттеры
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getSqlText() { return sqlText; } // Изменено
    public void setSqlText(String sqlText) { this.sqlText = sqlText; } // Изменено

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isLabQuery() { return isLabQuery; } // Изменено
    public void setLabQuery(boolean labQuery) { isLabQuery = labQuery; } // Изменено

    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    @Override
    public String toString() {
        return name + (description != null ? " - " + description : "");
    }
}