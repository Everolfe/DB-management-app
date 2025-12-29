package com.github.everolfe.model;

import java.io.File;
import java.util.Date;

public class BackupInfo {
    private String name;
    private File backupFile;
    private Date createdDate;
    private long size;
    private BackupType type;
    private String description;

    public enum BackupType {
        FULL_DATABASE,      // Полная БД
        SINGLE_TABLE,       // Одна таблица
        SCHEMA_ONLY,        // Только структура
        DATA_ONLY           // Только данные
    }

    // Конструкторы, геттеры, сеттеры
    public BackupInfo() {}

    public BackupInfo(String name, File backupFile, BackupType type) {
        this.name = name;
        this.backupFile = backupFile;
        this.type = type;
        this.createdDate = new Date();
        this.size = backupFile.length();
    }

    // Геттеры/сеттеры
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public File getBackupFile() { return backupFile; }
    public void setBackupFile(File backupFile) {
        this.backupFile = backupFile;
        this.size = backupFile.length();
    }

    public Date getCreatedDate() { return createdDate; }
    public void setCreatedDate(Date createdDate) { this.createdDate = createdDate; }

    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }

    public BackupType getType() { return type; }
    public void setType(BackupType type) { this.type = type; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getFormattedSize() {
        if (size < 1024) return size + " B";
        if (size < 1024 * 1024) return String.format("%.1f KB", size / 1024.0);
        if (size < 1024 * 1024 * 1024) return String.format("%.1f MB", size / (1024.0 * 1024));
        return String.format("%.1f GB", size / (1024.0 * 1024 * 1024));
    }

    @Override
    public String toString() {
        return name + " (" + type + ") - " + getFormattedSize();
    }
}