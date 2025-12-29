package com.github.everolfe.dao;

import com.github.everolfe.model.BackupInfo;
import com.github.everolfe.util.DatabaseConnector;

import java.io.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class BackupDAO {

    /**
     * Создает полный бэкап базы данных
     */
    public File createFullBackup(String backupName, String description) throws SQLException, IOException {
        System.out.println("Начало создания бэкапа через pg_dump: " + backupName);

        try {
            DatabaseConnector.refreshConnection();
        } catch (SQLException e) {
            System.err.println("Warning: Failed to refresh connection: " + e.getMessage());
        }

        checkConnection();

        // Создаем директорию для бэкапов
        File backupDir = new File("backups");
        if (!backupDir.exists()) {
            System.out.println("Создаем директорию backups");
            backupDir.mkdirs();
        }

        // Генерируем имя файла с временной меткой
        String timestamp = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(new java.util.Date());
        String fileName = "backup_" + backupName + "_" + timestamp + ".sql";
        File backupFile = new File(backupDir, fileName);

        System.out.println("Создаем файл: " + backupFile.getAbsolutePath());

        try (Connection conn = DatabaseConnector.getConnection()) {
            // Получаем параметры подключения из DatabaseConnector
            String databaseUrl = conn.getMetaData().getURL();
            String username = null;
            String password = "0916310";
            String databaseName = conn.getCatalog();

            // Пытаемся получить данные из URL (jdbc:postgresql://host:port/database)
            Pattern urlPattern = Pattern.compile("jdbc:postgresql://([^:]+)(?::(\\d+))?/([^?]+)");
            Matcher matcher = urlPattern.matcher(databaseUrl);

            String host = "localhost";
            String port = "5432";

            if (matcher.find()) {
                host = matcher.group(1);
                if (matcher.group(2) != null) {
                    port = matcher.group(2);
                }
                databaseName = matcher.group(3);
            }

            // Пытаемся получить имя пользователя из соединения
            DatabaseMetaData metaData = conn.getMetaData();
            username = metaData.getUserName();

            System.out.println("Параметры подключения:");
            System.out.println("  Host: " + host);
            System.out.println("  Port: " + port);
            System.out.println("  Database: " + databaseName);
            System.out.println("  Username: " + username);

            // Путь к pg_dump
            String pgDumpPath = "C:\\Program Files\\PostgreSQL\\17\\bin\\pg_dump.exe";
            File pgDumpExe = new File(pgDumpPath);

            if (!pgDumpExe.exists()) {
                System.err.println("pg_dump не найден по пути: " + pgDumpPath);
                System.err.println("Используем стандартный путь из PATH...");
                pgDumpPath = "pg_dump";
            }

            // Формируем команду для pg_dump
            List<String> command = new ArrayList<>();
            command.add(pgDumpPath);
            command.add("-h");
            command.add(host);
            command.add("-p");
            command.add(port);
            command.add("-U");
            command.add(username);
            command.add("-d");
            command.add(databaseName);
            //command.add("--no-owner");  // Не добавлять информацию о владельце
            command.add("--no-privileges"); // Не добавлять привилегии
            //command.add("--clean"); // Добавить команды для очистки перед созданием
            //command.add("--create"); // Добавить команду CREATE DATABASE
            //command.add("--if-exists"); // Использовать IF EXISTS при удалении
            command.add("--file=" + backupFile.getAbsolutePath());
            command.add("--verbose"); // Подробный вывод

            System.out.println("Выполняем команду pg_dump...");
            System.out.println("Команда: " + String.join(" ", command));

            // Создаем ProcessBuilder для выполнения команды
            ProcessBuilder processBuilder = new ProcessBuilder(command);

            // Устанавливаем переменные окружения
            Map<String, String> env = processBuilder.environment();
            if (password != null) {
                env.put("PGPASSWORD", password);
            }
            // Добавляем путь к PostgreSQL в PATH на всякий случай
            env.put("PATH", "C:\\Program Files\\PostgreSQL\\17\\bin;" + env.get("PATH"));

            // Перенаправляем stderr в stdout
            processBuilder.redirectErrorStream(true);

            // Запускаем процесс
            Process process = processBuilder.start();

            // Читаем вывод процесса
            try (BufferedReader processOutput = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = processOutput.readLine()) != null) {
                    System.out.println("pg_dump: " + line);
                }
            }

            // Ждем завершения процесса
            int exitCode = process.waitFor();

            if (exitCode != 0) {
                throw new IOException("pg_dump завершился с ошибкой, код: " + exitCode);
            }

            // Проверяем, что файл создан и не пустой
            if (!backupFile.exists() || backupFile.length() == 0) {
                throw new IOException("Файл бэкапа не был создан или пустой");
            }

            // Добавляем комментарии в начало файла
            addHeaderToBackupFile(backupFile, backupName, description);

            System.out.println("Бэкап успешно создан через pg_dump: " + backupFile.getAbsolutePath());
            System.out.println("Размер файла: " + backupFile.length() + " байт");

            return backupFile;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Процесс бэкапа был прерван", e);
        } catch (Exception e) {
            System.err.println("Ошибка при создании бэкапа: " + e.getMessage());
            e.printStackTrace();

            if (backupFile.exists()) {
                System.out.println("Удаляем поврежденный файл бэкапа");
                backupFile.delete();
            }
            throw e;
        }
    }

    /**
     * Добавляет заголовок с комментариями в файл бэкапа
     */
    private void addHeaderToBackupFile(File backupFile, String backupName, String description) throws IOException {
        File tempFile = new File(backupFile.getAbsolutePath() + ".tmp");

        try (PrintWriter writer = new PrintWriter(new FileWriter(tempFile));
             BufferedReader reader = new BufferedReader(new FileReader(backupFile))) {

            // Записываем заголовок
            writer.println("-- Full Database Backup created by pg_dump");
            writer.println("-- Backup Name: " + backupName);
            writer.println("-- Created: " + new java.util.Date());
            writer.println("-- Description: " + description);
            writer.println("-- Restore using: psql -U username -d database -f " + backupFile.getName());
            writer.println("-- или используйте функцию восстановления в приложении");
            writer.println();

            // Копируем содержимое оригинального файла
            String line;
            while ((line = reader.readLine()) != null) {
                writer.println(line);
            }
        }

        // Заменяем оригинальный файл временным
        if (backupFile.delete()) {
            if (!tempFile.renameTo(backupFile)) {
                throw new IOException("Не удалось переименовать временный файл");
            }
        } else {
            throw new IOException("Не удалось удалить оригинальный файл бэкапа");
        }
    }

    /**
     * Создает бэкап конкретной таблицы
     */
    public File createTableBackup(String schema, String tableName,
                                  BackupInfo.BackupType backupType) throws SQLException, IOException {

        checkConnection();
        File backupDir = new File("backups/tables");
        if (!backupDir.exists()) {
            backupDir.mkdirs();
        }

        String timestamp = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(new java.util.Date());
        String fileName = "table_" + tableName + "_" + timestamp + ".sql";
        File backupFile = new File(backupDir, fileName);

        try (Connection conn = DatabaseConnector.getConnection();
             PrintWriter writer = new PrintWriter(new FileWriter(backupFile))) {

            writer.println("-- Table Backup: " + schema + "." + tableName);
            writer.println("-- Type: " + backupType);
            writer.println("-- Created: " + new java.util.Date());
            writer.println();

            switch (backupType) {
                case SCHEMA_ONLY:
                    saveTableStructure(conn, schema, tableName, writer);
                    break;
                case DATA_ONLY:
                    saveTableData(conn, schema, tableName, writer);
                    break;
                case SINGLE_TABLE:
                    saveTableStructure(conn, schema, tableName, writer);
                    saveTableData(conn, schema, tableName, writer);
                    break;
            }

            return backupFile;

        } catch (Exception e) {
            if (backupFile.exists()) {
                backupFile.delete();
            }
            throw e;
        }
    }

    /**
     * Восстанавливает базу данных из бэкапа с помощью psql
     */
    public void restoreFromBackup(File backupFile) throws SQLException, IOException {
        checkConnection();

        try (Connection conn = DatabaseConnector.getConnection()) {
            // Получаем параметры подключения
            String databaseUrl = conn.getMetaData().getURL();
            String username = null;
            String password = "0916310";
            String databaseName = conn.getCatalog();

            Pattern urlPattern = Pattern.compile("jdbc:postgresql://([^:]+)(?::(\\d+))?/([^?]+)");
            Matcher matcher = urlPattern.matcher(databaseUrl);

            String host = "localhost";
            String port = "5432";

            if (matcher.find()) {
                host = matcher.group(1);
                if (matcher.group(2) != null) {
                    port = matcher.group(2);
                }
                databaseName = matcher.group(3);
            }

            DatabaseMetaData metaData = conn.getMetaData();
            username = metaData.getUserName();

            // Получаем пароль (нужно реализовать)


            System.out.println("Параметры восстановления:");
            System.out.println("  Host: " + host);
            System.out.println("  Port: " + port);
            System.out.println("  Database: " + databaseName);
            System.out.println("  Username: " + username);
            System.out.println("  Backup file: " + backupFile.getAbsolutePath());

            // Вариант 1: Использовать psql с опцией --clean
            restoreUsingPsqlWithClean(host, port, username, password, databaseName, backupFile);

            System.out.println("Восстановление успешно завершено");

        } catch (Exception e) {
            System.err.println("Ошибка при восстановлении: " + e.getMessage());
            e.printStackTrace();
            //throw e;
        }
    }

    /**
     * Восстановление через psql с предварительной очисткой базы
     */
    private void restoreUsingPsqlWithClean(String host, String port, String username,
                                           String password, String databaseName,
                                           File backupFile) throws IOException, InterruptedException {

        // Путь к psql
        String psqlPath = "C:\\Program Files\\PostgreSQL\\17\\bin\\psql.exe";
        File psqlExe = new File(psqlPath);

        if (!psqlExe.exists()) {
            System.err.println("psql не найден по пути: " + psqlPath);
            System.err.println("Используем стандартный путь из PATH...");
            psqlPath = "psql";
        }

        // Команда для очистки базы (удаляем все объекты)
        System.out.println("Очищаем базу данных перед восстановлением...");

        List<String> clearCommand = new ArrayList<>();
        clearCommand.add(psqlPath);
        clearCommand.add("-h");
        clearCommand.add(host);
        clearCommand.add("-p");
        clearCommand.add(port);
        clearCommand.add("-U");
        clearCommand.add(username);
        clearCommand.add("-d");
        clearCommand.add(databaseName);
        clearCommand.add("-c");
        clearCommand.add("DROP SCHEMA public CASCADE; CREATE SCHEMA public;");

        executePsqlCommand(clearCommand, password, "Очистка базы");

        // Команда для восстановления
        System.out.println("Выполняем восстановление из бэкапа...");

        List<String> restoreCommand = new ArrayList<>();
        restoreCommand.add(psqlPath);
        restoreCommand.add("-h");
        restoreCommand.add(host);
        restoreCommand.add("-p");
        restoreCommand.add(port);
        restoreCommand.add("-U");
        restoreCommand.add(username);
        restoreCommand.add("-d");
        restoreCommand.add(databaseName);
        restoreCommand.add("-f");
        restoreCommand.add(backupFile.getAbsolutePath());
        restoreCommand.add("-v");
        restoreCommand.add("ON_ERROR_STOP=1");

        executePsqlCommand(restoreCommand, password, "Восстановление");
    }

    private void executePsqlCommand(List<String> command, String password,
                                    String operationName) throws IOException, InterruptedException {

        System.out.println(operationName + " команда: " + String.join(" ", command));

        ProcessBuilder processBuilder = new ProcessBuilder(command);

        // Устанавливаем переменные окружения с паролем
        Map<String, String> env = processBuilder.environment();
        if (password != null && !password.isEmpty()) {
            env.put("PGPASSWORD", password);
        }
        env.put("PATH", "C:\\Program Files\\PostgreSQL\\17\\bin;" + env.get("PATH"));

        // Перенаправляем stderr в stdout
        processBuilder.redirectErrorStream(true);

        // Запускаем процесс
        Process process = processBuilder.start();

        // Читаем вывод процесса в реальном времени
        Thread outputReader = new Thread(() -> {
            try (BufferedReader processOutput = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = processOutput.readLine()) != null) {
                    System.out.println("psql [" + operationName + "]: " + line);
                }
            } catch (IOException e) {
                System.err.println("Ошибка чтения вывода psql: " + e.getMessage());
            }
        });
        outputReader.start();

        // Ждем завершения процесса
        int exitCode = process.waitFor();
        outputReader.join();

        if (exitCode != 0) {
            throw new IOException("psql " + operationName + " завершился с ошибкой, код: " + exitCode);
        }
    }
    /**
     * Получает список существующих бэкапов
     */
    public List<BackupInfo> getAvailableBackups() {
        List<BackupInfo> backups = new ArrayList<>();
        File backupDir = new File("backups");

        if (!backupDir.exists()) {
            return backups;
        }

        // Ищем все SQL файлы
        findBackupFiles(backupDir, backups);

        // Сортируем по дате создания (новые сверху)
        backups.sort((b1, b2) ->
                Long.compare(b2.getBackupFile().lastModified(),
                        b1.getBackupFile().lastModified()));

        return backups;
    }

    // Вспомогательные методы

    private void saveDatabaseStructure(Connection conn, PrintWriter writer) throws SQLException {
        writer.println("-- DATABASE STRUCTURE");
        writer.println();

        // Получаем все пользовательские таблицы
        String sql = """
        SELECT table_schema, table_name
        FROM information_schema.tables
        WHERE table_schema NOT IN ('pg_catalog', 'information_schema')
        AND table_type = 'BASE TABLE'
        ORDER BY table_schema, table_name
        """;

        Statement stmt = null;
        ResultSet rs = null;

        try {
            stmt = conn.createStatement();
            rs = stmt.executeQuery(sql);

            while (rs.next()) {
                String schema = rs.getString("table_schema");
                String tableName = rs.getString("table_name");

                writer.println("-- Table: " + schema + "." + tableName);
                saveTableStructure(conn, schema, tableName, writer);
                writer.println();
            }
        } finally {
            // Закрываем ResultSet и Statement явно
            if (rs != null) {
                try { rs.close(); } catch (SQLException e) { /* игнорируем */ }
            }
            if (stmt != null) {
                try { stmt.close(); } catch (SQLException e) { /* игнорируем */ }
            }
        }
    }

    private void saveTableStructure(Connection conn, String schema,
                                    String tableName, PrintWriter writer) throws SQLException {

        writer.println("-- Structure for table: " + schema + "." + tableName);
        writer.println();

        // Получаем информацию о колонках таблицы
        String columnsSql = """
        SELECT 
            a.attname AS column_name,
            pg_catalog.format_type(a.atttypid, a.atttypmod) AS data_type,
            CASE 
                WHEN a.attnotnull THEN 'NOT NULL' 
                ELSE '' 
            END AS is_nullable,
            COALESCE(pg_catalog.pg_get_expr(d.adbin, d.adrelid), '') AS column_default
        FROM 
            pg_catalog.pg_attribute a
        LEFT JOIN pg_catalog.pg_attrdef d ON (d.adrelid = a.attrelid AND d.adnum = a.attnum)
        WHERE 
            a.attrelid = ?::regclass
            AND a.attnum > 0
            AND NOT a.attisdropped
        ORDER BY a.attnum
        """;

        PreparedStatement pstmt = null;
        ResultSet rs = null;
        PreparedStatement pkStmt = null;
        ResultSet pkRs = null;

        try {
            pstmt = conn.prepareStatement(columnsSql);
            pstmt.setString(1, schema + "." + tableName);

            rs = pstmt.executeQuery();
            StringBuilder createTable = new StringBuilder();
            createTable.append("CREATE TABLE ").append(schema).append(".").append(tableName).append(" (\n");

            List<String> columns = new ArrayList<>();
            List<String> primaryKeys = new ArrayList<>();

            while (rs.next()) {
                String columnName = rs.getString("column_name");
                String dataType = rs.getString("data_type");
                String isNullable = rs.getString("is_nullable");
                String columnDefault = rs.getString("column_default");

                StringBuilder columnDef = new StringBuilder();
                columnDef.append("    ").append(columnName).append(" ").append(dataType);

                if (!columnDefault.isEmpty()) {
                    columnDef.append(" DEFAULT ").append(columnDefault);
                }

                if (!isNullable.isEmpty()) {
                    columnDef.append(" ").append(isNullable);
                }

                columns.add(columnDef.toString());
            }

            // Закрываем ResultSet для запроса колонок перед следующим запросом
            if (rs != null) {
                rs.close();
                rs = null;
            }

            // Получаем первичные ключи
            String pkSql = """
            SELECT 
                a.attname
            FROM 
                pg_catalog.pg_index i
            JOIN pg_catalog.pg_attribute a ON (a.attrelid = i.indrelid AND a.attnum = ANY(i.indkey))
            WHERE 
                i.indrelid = ?::regclass
                AND i.indisprimary
            ORDER BY i.indkey
            """;

            pkStmt = conn.prepareStatement(pkSql);
            pkStmt.setString(1, schema + "." + tableName);
            pkRs = pkStmt.executeQuery();

            while (pkRs.next()) {
                primaryKeys.add(pkRs.getString("attname"));
            }

            // Добавляем первичные ключи как отдельное ограничение
            if (!primaryKeys.isEmpty()) {
                columns.add("    PRIMARY KEY (" + String.join(", ", primaryKeys) + ")");
            }

            createTable.append(String.join(",\n", columns));
            createTable.append("\n);");

            writer.println(createTable.toString());
            writer.println();

            // Получаем и добавляем индексы (кроме первичного ключа)
            saveTableIndexes(conn, schema, tableName, writer);

        } finally {
            // Закрываем все ресурсы
            if (pkRs != null) {
                try { pkRs.close(); } catch (SQLException e) { /* игнорируем */ }
            }
            if (pkStmt != null) {
                try { pkStmt.close(); } catch (SQLException e) { /* игнорируем */ }
            }
            if (rs != null) {
                try { rs.close(); } catch (SQLException e) { /* игнорируем */ }
            }
            if (pstmt != null) {
                try { pstmt.close(); } catch (SQLException e) { /* игнорируем */ }
            }
        }
    }

    private void saveTableIndexes(Connection conn, String schema,
                                  String tableName, PrintWriter writer) throws SQLException {
        String indexesSql = """
        SELECT 
            indexname,
            indexdef
        FROM 
            pg_indexes
        WHERE 
            schemaname = ?
            AND tablename = ?
            AND indexname NOT LIKE '%_pkey'
        ORDER BY indexname
        """;

        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            pstmt = conn.prepareStatement(indexesSql);
            pstmt.setString(1, schema);
            pstmt.setString(2, tableName);

            rs = pstmt.executeQuery();

            while (rs.next()) {
                String indexDef = rs.getString("indexdef");
                writer.println(indexDef + ";");
            }
        } finally {
            if (rs != null) {
                try { rs.close(); } catch (SQLException e) { /* игнорируем */ }
            }
            if (pstmt != null) {
                try { pstmt.close(); } catch (SQLException e) { /* игнорируем */ }
            }
        }

        writer.println();
    }

    private void saveDatabaseData(Connection conn, PrintWriter writer) throws SQLException {
        writer.println();
        writer.println("-- DATABASE DATA");
        writer.println();

        // Получаем все пользовательские таблицы
        String sql = """
            SELECT table_schema, table_name
            FROM information_schema.tables
            WHERE table_schema NOT IN ('pg_catalog', 'information_schema')
            AND table_type = 'BASE TABLE'
            ORDER BY table_schema, table_name
            """;

        Statement stmt = null;
        ResultSet rs = null;

        try {
            stmt = conn.createStatement();
            rs = stmt.executeQuery(sql);

            while (rs.next()) {
                String schema = rs.getString("table_schema");
                String tableName = rs.getString("table_name");

                saveTableData(conn, schema, tableName, writer);
                writer.println();
            }
        } finally {
            if (rs != null) {
                try { rs.close(); } catch (SQLException e) { /* игнорируем */ }
            }
            if (stmt != null) {
                try { stmt.close(); } catch (SQLException e) { /* игнорируем */ }
            }
        }
    }

    private void saveTableData(Connection conn, String schema,
                               String tableName, PrintWriter writer) throws SQLException {

        writer.println("-- Data for table: " + schema + "." + tableName);

        String selectSql = "SELECT * FROM " + schema + "." + tableName;

        Statement stmt = null;
        ResultSet rs = null;

        try {
            stmt = conn.createStatement();
            rs = stmt.executeQuery(selectSql);

            ResultSetMetaData meta = rs.getMetaData();
            int columnCount = meta.getColumnCount();

            while (rs.next()) {
                StringBuilder insertSql = new StringBuilder();
                insertSql.append("INSERT INTO ").append(schema).append(".").append(tableName)
                        .append(" VALUES (");

                for (int i = 1; i <= columnCount; i++) {
                    Object value = rs.getObject(i);

                    if (value == null) {
                        insertSql.append("NULL");
                    } else if (value instanceof Number) {
                        insertSql.append(value);
                    } else if (value instanceof Boolean) {
                        insertSql.append(value);
                    } else {
                        // Экранируем строки
                        String strValue = value.toString()
                                .replace("'", "''")
                                .replace("\\", "\\\\");
                        insertSql.append("'").append(strValue).append("'");
                    }

                    if (i < columnCount) {
                        insertSql.append(", ");
                    }
                }

                insertSql.append(");");
                writer.println(insertSql.toString());
            }
        } finally {
            if (rs != null) {
                try { rs.close(); } catch (SQLException e) { /* игнорируем */ }
            }
            if (stmt != null) {
                try { stmt.close(); } catch (SQLException e) { /* игнорируем */ }
            }
        }
    }

    private void saveIndexesAndConstraints(Connection conn, PrintWriter writer) throws SQLException {
        writer.println();
        writer.println("-- INDEXES AND CONSTRAINTS");
        writer.println();

        // Получаем все ограничения кроме первичных ключей (они уже в CREATE TABLE)
        String constraintsSql = """
        SELECT 
            conname,
            pg_catalog.pg_get_constraintdef(r.oid, true) as condef
        FROM 
            pg_catalog.pg_constraint r
        WHERE 
            r.contype IN ('f', 'c', 'u')  -- внешние ключи, check, unique
            AND r.conrelid != 0
        ORDER BY conname
        """;

        Statement stmt = null;
        ResultSet rs = null;

        try {
            stmt = conn.createStatement();
            rs = stmt.executeQuery(constraintsSql);

            while (rs.next()) {
                String constraintDef = rs.getString("condef");
                writer.println("ALTER TABLE ADD CONSTRAINT " + constraintDef + ";");
            }
        } finally {
            if (rs != null) {
                try { rs.close(); } catch (SQLException e) { /* игнорируем */ }
            }
            if (stmt != null) {
                try { stmt.close(); } catch (SQLException e) { /* игнорируем */ }
            }
        }
    }

    private void findBackupFiles(File directory, List<BackupInfo> backups) {
        File[] files = directory.listFiles();
        if (files == null) return;

        for (File file : files) {
            if (file.isDirectory()) {
                findBackupFiles(file, backups);
            } else if (file.getName().toLowerCase().endsWith(".sql")) {
                BackupInfo backup = createBackupInfoFromFile(file);
                if (backup != null) {
                    backups.add(backup);
                }
            }
        }
    }

    private BackupInfo createBackupInfoFromFile(File file) {
        try {
            BackupInfo.BackupType type = determineBackupType(file);
            String name = file.getName().replace(".sql", "");

            BackupInfo backup = new BackupInfo();
            backup.setName(name);
            backup.setBackupFile(file);
            backup.setType(type);
            backup.setCreatedDate(new java.util.Date(file.lastModified()));

            // Читаем описание из файла
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("Description:")) {
                        backup.setDescription(line.substring(line.indexOf(":") + 1).trim());
                        break;
                    }
                }
            }

            return backup;

        } catch (Exception e) {
            return null;
        }
    }

    private BackupInfo.BackupType determineBackupType(File file) {
        String name = file.getName().toLowerCase();

        if (name.contains("full_") || name.contains("database_")) {
            return BackupInfo.BackupType.FULL_DATABASE;
        } else if (name.contains("table_")) {
            return BackupInfo.BackupType.SINGLE_TABLE;
        } else if (name.contains("schema_")) {
            return BackupInfo.BackupType.SCHEMA_ONLY;
        } else if (name.contains("data_")) {
            return BackupInfo.BackupType.DATA_ONLY;
        }

        return BackupInfo.BackupType.FULL_DATABASE;
    }

    /**
     * Сжимает бэкап в ZIP архив
     */
    public File compressBackup(File backupFile) throws IOException {
        File zipFile = new File(backupFile.getParent(), backupFile.getName() + ".zip");

        try (FileOutputStream fos = new FileOutputStream(zipFile);
             ZipOutputStream zos = new ZipOutputStream(fos);
             FileInputStream fis = new FileInputStream(backupFile)) {

            ZipEntry zipEntry = new ZipEntry(backupFile.getName());
            zos.putNextEntry(zipEntry);

            byte[] buffer = new byte[1024];
            int length;
            while ((length = fis.read(buffer)) > 0) {
                zos.write(buffer, 0, length);
            }

            zos.closeEntry();
        }

        // Удаляем оригинальный файл
        backupFile.delete();

        return zipFile;
    }

    private void checkConnection() throws SQLException {
        if (!DatabaseConnector.isConnected()) {
            throw new SQLException("Нет активного соединения с БД");
        }
    }
}