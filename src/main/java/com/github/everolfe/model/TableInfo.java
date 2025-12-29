package com.github.everolfe.model;

import java.util.ArrayList;
import java.util.List;

public class TableInfo {
    private String name;
    private String schema = "public";
    private List<ColumnInfo> columns = new ArrayList<>();
    private long rowCount;

    public TableInfo() {}

    public TableInfo(String name) {
        this.name = name;
    }

    // Геттеры и сеттеры
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSchema() { return schema; }
    public void setSchema(String schema) { this.schema = schema; }

    public List<ColumnInfo> getColumns() { return columns; }
    public void setColumns(List<ColumnInfo> columns) { this.columns = columns; }

    public long getRowCount() { return rowCount; }
    public void setRowCount(long rowCount) { this.rowCount = rowCount; }

    public void addColumn(ColumnInfo column) {
        this.columns.add(column);
    }

    public String getFullName() {
        return schema + "." + name;
    }

    @Override
    public String toString() {
        return name + " (" + rowCount + " rows)";
    }
}