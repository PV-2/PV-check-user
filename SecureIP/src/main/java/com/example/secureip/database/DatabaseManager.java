package com.example.secureip.database;

import com.example.secureip.SecureIPPlugin;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseManager {
    private final SecureIPPlugin plugin;
    private HikariDataSource dataSource;
    private String dbType;
    private DatabaseQueries queries;

    public DatabaseManager(SecureIPPlugin plugin) {
        this.plugin = plugin;
    }

    public void connect() {
        FileConfiguration config = plugin.getConfig();
        dbType = config.getString("database.type", "sqlite").toLowerCase();
        this.queries = new DatabaseQueries(this);
        
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setPoolName("SecureIP-Pool");
        hikariConfig.setMaximumPoolSize(config.getInt("database.pool-size", 10));

        if (dbType.equals("sqlite")) {
            File dbFile = new File(plugin.getDataFolder(), "database.db");
            hikariConfig.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
            hikariConfig.setDriverClassName("org.sqlite.JDBC");
        } else {
            String host = config.getString("database.host", "localhost");
            int port = config.getInt("database.port", 3306);
            String database = config.getString("database.database", "secureip");
            
            if (dbType.equals("postgresql")) {
                hikariConfig.setJdbcUrl("jdbc:postgresql://" + host + ":" + port + "/" + database);
                hikariConfig.setDriverClassName("org.postgresql.Driver");
            } else { // mysql
                hikariConfig.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=false");
                hikariConfig.setDriverClassName("com.mysql.cj.jdbc.Driver");
            }
            hikariConfig.setUsername(config.getString("database.username", "root"));
            hikariConfig.setPassword(config.getString("database.password", ""));
        }

        hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
        hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
        hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        this.dataSource = new HikariDataSource(hikariConfig);
        plugin.getLogger().info("Connected to database (" + dbType + ").");
        
        createTables();
    }

    private void createTables() {
        String autoIncrement = dbType.equals("sqlite") ? "AUTOINCREMENT" : (dbType.equals("postgresql") ? "SERIAL" : "AUTO_INCREMENT");
        String idType = dbType.equals("postgresql") ? "SERIAL PRIMARY KEY" : "INTEGER PRIMARY KEY " + autoIncrement;
        
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            // players table
            stmt.execute("CREATE TABLE IF NOT EXISTS players (" +
                    "uuid VARCHAR(36) PRIMARY KEY, " +
                    "nickname VARCHAR(16), " +
                    "discord_id VARCHAR(32), " +
                    "risk_score INTEGER DEFAULT 0, " +
                    "last_ip VARCHAR(45), " +
                    "account_locked BOOLEAN DEFAULT FALSE" +
                    ");");

            // trusted_ips table
            stmt.execute("CREATE TABLE IF NOT EXISTS trusted_ips (" +
                    (dbType.equals("sqlite") ? "id INTEGER PRIMARY KEY AUTOINCREMENT" : (dbType.equals("postgresql") ? "id SERIAL PRIMARY KEY" : "id INT AUTO_INCREMENT PRIMARY KEY")) + ", " +
                    "uuid VARCHAR(36), " +
                    "ip VARCHAR(45), " +
                    "added_at BIGINT" +
                    ");");

            // blacklist_ips table
            stmt.execute("CREATE TABLE IF NOT EXISTS blacklist_ips (" +
                    "ip VARCHAR(45) PRIMARY KEY, " +
                    "reason TEXT, " +
                    "added_at BIGINT" +
                    ");");

            // user_blocked_ips table
            stmt.execute("CREATE TABLE IF NOT EXISTS user_blocked_ips (" +
                    (dbType.equals("sqlite") ? "id INTEGER PRIMARY KEY AUTOINCREMENT" : (dbType.equals("postgresql") ? "id SERIAL PRIMARY KEY" : "id INT AUTO_INCREMENT PRIMARY KEY")) + ", " +
                    "uuid VARCHAR(36), " +
                    "ip VARCHAR(45), " +
                    "added_at BIGINT" +
                    ");");

            // ip_history table
            stmt.execute("CREATE TABLE IF NOT EXISTS ip_history (" +
                    (dbType.equals("sqlite") ? "id INTEGER PRIMARY KEY AUTOINCREMENT" : (dbType.equals("postgresql") ? "id SERIAL PRIMARY KEY" : "id INT AUTO_INCREMENT PRIMARY KEY")) + ", " +
                    "uuid VARCHAR(36), " +
                    "ip VARCHAR(45), " +
                    "country VARCHAR(64), " +
                    "isp VARCHAR(128), " +
                    "login_time BIGINT, " +
                    "risk_score INTEGER, " +
                    "is_vpn BOOLEAN DEFAULT FALSE" +
                    ");");

        } catch (SQLException e) {
            plugin.getLogger().severe("Failed to create database tables!");
            e.printStackTrace();
        }
    }

    public Connection getConnection() throws SQLException {
        if (dataSource == null) {
            throw new SQLException("DataSource is null! Not connected.");
        }
        return dataSource.getConnection();
    }

    public void disconnect() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            plugin.getLogger().info("Disconnected from database.");
        }
    }

    public DatabaseQueries getQueries() {
        return queries;
    }
}
