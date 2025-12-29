package com.github.everolfe.model;

import java.util.HashMap;
import java.util.Map;

public class RowData {
    private Map<String, Object> data = new HashMap<>();
    private boolean isNew = false;
    private boolean modified = false;

    public RowData() {
        this.isNew = true;
    }

    public RowData(Map<String, Object> initialData) {
        this.data.putAll(initialData);
        this.isNew = false;
    }

    public Object get(String columnName) {
        return data.get(columnName);
    }

    public void set(String columnName, Object value) {
        Object oldValue = data.get(columnName);
        data.put(columnName, value);

        if (!isNew && !equals(oldValue, value)) {
            modified = true;
        }
    }

    public Map<String, Object> getData() {
        return new HashMap<>(data);
    }

    public boolean isNew() {
        return isNew;
    }

    public boolean isModified() {
        return modified;
    }

    public void setModified(boolean modified) {
        this.modified = modified;
    }

    public void markAsSaved() {
        this.isNew = false;
        this.modified = false;
    }

    private boolean equals(Object a, Object b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }
}