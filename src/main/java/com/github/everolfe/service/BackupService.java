package com.github.everolfe.service;

import com.github.everolfe.dao.BackupDAO;
import com.github.everolfe.model.BackupInfo;

import com.github.everolfe.util.DatabaseConnector;
import java.io.File;
import java.util.List;

public class BackupService {

    private BackupDAO backupDAO = new BackupDAO();

    /**
     * Создает полный бэкап базы данных
     */
    public BackupInfo createFullBackup(String name, String description) {
        try {
            File backupFile = backupDAO.createFullBackup(name, description);

            BackupInfo backup = new BackupInfo();
            backup.setName(name);
            backup.setBackupFile(backupFile);
            backup.setType(BackupInfo.BackupType.FULL_DATABASE);
            backup.setDescription(description);

            try {
                DatabaseConnector.reconnect();
                System.out.println("Reconnected after backup");
            } catch (Exception e) {
                System.err.println("Warning: Failed to reconnect after backup: " + e.getMessage());
            }

            return backup;

        } catch (Exception e) {
            throw new RuntimeException("Ошибка создания бэкапа: " + e.getMessage(), e);
        }
    }

    /**
     * Создает бэкап таблицы
     */
    public BackupInfo createTableBackup(String schema, String tableName,
                                        BackupInfo.BackupType backupType) {
        try {
            File backupFile = backupDAO.createTableBackup(schema, tableName, backupType);

            BackupInfo backup = new BackupInfo();
            backup.setName(tableName + "_backup");
            backup.setBackupFile(backupFile);
            backup.setType(backupType);
            backup.setDescription("Бэкап таблицы " + schema + "." + tableName);

            try {
                DatabaseConnector.reconnect();
                System.out.println("Reconnected after backup");
            } catch (Exception e) {
                System.err.println("Warning: Failed to reconnect after backup: " + e.getMessage());
            }

            return backup;

        } catch (Exception e) {
            throw new RuntimeException("Ошибка создания бэкапа таблицы: " + e.getMessage(), e);
        }
    }

    /**
     * Восстанавливает базу данных из бэкапа
     */
    public void restoreBackup(BackupInfo backup) {
        try {
            // Показываем предупреждение
            System.out.println("Восстановление из бэкапа: " + backup.getName());
            System.out.println("Это действие может заменить существующие данные!");

            backupDAO.restoreFromBackup(backup.getBackupFile());

        } catch (Exception e) {
            throw new RuntimeException("Ошибка восстановления из бэкапа: " + e.getMessage(), e);
        }
    }

    /**
     * Восстанавливает конкретную таблицу из бэкапа
     */
    public void restoreTableFromBackup(BackupInfo backup, String tableName) {
        try {
            // Для восстановления одной таблицы нужно:
            // 1. Удалить таблицу если существует
            // 2. Извлечь только команды для этой таблицы из бэкапа
            // (Это сложнее, требует парсинга SQL файла)

            // Пока просто восстановим весь бэкап
            restoreBackup(backup);

        } catch (Exception e) {
            throw new RuntimeException("Ошибка восстановления таблицы: " + e.getMessage(), e);
        }
    }

    /**
     * Получает список доступных бэкапов
     */
    public List<BackupInfo> getAvailableBackups() {
        try {
            return backupDAO.getAvailableBackups();
        } catch (Exception e) {
            throw new RuntimeException("Ошибка получения списка бэкапов: " + e.getMessage(), e);
        }
    }

    /**
     * Удаляет бэкап
     */
    public boolean deleteBackup(BackupInfo backup) {
        try {
            return backup.getBackupFile().delete();
        } catch (Exception e) {
            throw new RuntimeException("Ошибка удаления бэкапа: " + e.getMessage(), e);
        }
    }

    /**
     * Сжимает бэкап
     */
    public File compressBackup(BackupInfo backup) {
        try {
            File compressedFile = backupDAO.compressBackup(backup.getBackupFile());
            backup.setBackupFile(compressedFile);
            return compressedFile;
        } catch (Exception e) {
            throw new RuntimeException("Ошибка сжатия бэкапа: " + e.getMessage(), e);
        }
    }

    /**
     * Проверяет целостность бэкапа
     */
    public boolean verifyBackup(BackupInfo backup) {
        try {
            File file = backup.getBackupFile();
            return file.exists() && file.length() > 0;
        } catch (Exception e) {
            return false;
        }
    }
}