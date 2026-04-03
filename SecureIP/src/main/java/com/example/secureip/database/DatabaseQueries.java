package com.example.secureip.database;

import com.example.secureip.models.IPHistory;
import com.example.secureip.models.PlayerData;
import org.bukkit.Bukkit;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class DatabaseQueries {

    private final DatabaseManager db;

    public DatabaseQueries(DatabaseManager db) {
        this.db = db;
    }

    public CompletableFuture<Optional<PlayerData>> getPlayer(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement("SELECT * FROM players WHERE uuid = ?")) {
                stmt.setString(1, uuid.toString());
                ResultSet rs = stmt.executeQuery();
                if (rs.next()) {
                    return Optional.of(new PlayerData(
                            rs.getString("uuid"),
                            rs.getString("nickname"),
                            rs.getString("discord_id"),
                            rs.getInt("risk_score"),
                            rs.getString("last_ip"),
                            rs.getBoolean("account_locked")
                    ));
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
            return Optional.empty();
        });
    }

    public CompletableFuture<Void> savePlayer(PlayerData data) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "INSERT INTO players (uuid, nickname, discord_id, risk_score, last_ip, account_locked) " +
                                 "VALUES (?, ?, ?, ?, ?, ?) " +
                                 "ON CONFLICT(uuid) DO UPDATE SET " +
                                 "nickname=excluded.nickname, discord_id=excluded.discord_id, risk_score=excluded.risk_score, " +
                                 "last_ip=excluded.last_ip, account_locked=excluded.account_locked")) {
                 // Note: SQLite/PostgreSQL supports ON CONFLICT, MySQL supports ON DUPLICATE KEY UPDATE.
                 // To make it cross-compatible without messy SQL variations, we can just do an INSERT OR REPLACE or UPSERT.
                 // However, "ON CONFLICT(uuid)" works for SQLite/PostgreSQL. For MySQL it's "ON DUPLICATE KEY UPDATE".
                 // A simpler cross-platform approach: Check if exists.
                 checkAndUpsertPlayer(conn, data);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        });
    }

    private void checkAndUpsertPlayer(Connection conn, PlayerData data) throws SQLException {
        boolean exists;
        try (PreparedStatement test = conn.prepareStatement("SELECT 1 FROM players WHERE uuid = ?")) {
            test.setString(1, data.getUuid());
            exists = test.executeQuery().next();
        }

        if (exists) {
            try (PreparedStatement update = conn.prepareStatement(
                    "UPDATE players SET nickname=?, discord_id=?, risk_score=?, last_ip=?, account_locked=? WHERE uuid=?")) {
                update.setString(1, data.getNickname());
                update.setString(2, data.getDiscordId());
                update.setInt(3, data.getRiskScore());
                update.setString(4, data.getLastIp());
                update.setBoolean(5, data.isAccountLocked());
                update.setString(6, data.getUuid());
                update.executeUpdate();
            }
        } else {
            try (PreparedStatement insert = conn.prepareStatement(
                    "INSERT INTO players (uuid, nickname, discord_id, risk_score, last_ip, account_locked) VALUES (?, ?, ?, ?, ?, ?)")) {
                insert.setString(1, data.getUuid());
                insert.setString(2, data.getNickname());
                insert.setString(3, data.getDiscordId());
                insert.setInt(4, data.getRiskScore());
                insert.setString(5, data.getLastIp());
                insert.setBoolean(6, data.isAccountLocked());
                insert.executeUpdate();
            }
        }
    }

    public CompletableFuture<Void> addIpHistory(IPHistory history) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "INSERT INTO ip_history (uuid, ip, country, isp, login_time, risk_score, is_vpn) " +
                                 "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                stmt.setString(1, history.getUuid());
                stmt.setString(2, history.getIp());
                stmt.setString(3, history.getCountry());
                stmt.setString(4, history.getIsp());
                stmt.setLong(5, history.getLoginTime());
                stmt.setInt(6, history.getRiskScore());
                stmt.setBoolean(7, history.isVpn());
                stmt.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        });
    }

    public CompletableFuture<List<IPHistory>> getIpHistory(UUID uuid, int limit) {
        return CompletableFuture.supplyAsync(() -> {
            List<IPHistory> list = new ArrayList<>();
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "SELECT * FROM ip_history WHERE uuid = ? ORDER BY login_time DESC LIMIT ?")) {
                stmt.setString(1, uuid.toString());
                stmt.setInt(2, limit);
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    list.add(new IPHistory(
                            rs.getString("uuid"),
                            rs.getString("ip"),
                            rs.getString("country"),
                            rs.getString("isp"),
                            rs.getLong("login_time"),
                            rs.getInt("risk_score"),
                            rs.getBoolean("is_vpn")
                    ));
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
            return list;
        });
    }

    public CompletableFuture<Boolean> isTrustedIp(UUID uuid, String ip) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM trusted_ips WHERE uuid = ? AND ip = ?")) {
                stmt.setString(1, uuid.toString());
                stmt.setString(2, ip);
                return stmt.executeQuery().next();
            } catch (SQLException e) {
                e.printStackTrace();
            }
            return false;
        });
    }

    public CompletableFuture<Void> addTrustedIp(UUID uuid, String ip) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement("INSERT INTO trusted_ips (uuid, ip, added_at) VALUES (?, ?, ?)")) {
                stmt.setString(1, uuid.toString());
                stmt.setString(2, ip);
                stmt.setLong(3, System.currentTimeMillis());
                stmt.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        });
    }

    public CompletableFuture<Boolean> isBlacklisted(String ip) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM blacklist_ips WHERE ip = ?")) {
                stmt.setString(1, ip);
                return stmt.executeQuery().next();
            } catch (SQLException e) {
                e.printStackTrace();
            }
            return false;
        });
    }

    public CompletableFuture<Void> addBlacklistIp(String ip, String reason) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement("INSERT INTO blacklist_ips (ip, reason, added_at) VALUES (?, ?, ?)")) {
                stmt.setString(1, ip);
                stmt.setString(2, reason);
                stmt.setLong(3, System.currentTimeMillis());
                stmt.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        });
    }

    public CompletableFuture<Boolean> isIpBlockedByUser(UUID uuid, String ip) {
        return CompletableFuture.supplyAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement("SELECT 1 FROM user_blocked_ips WHERE uuid = ? AND ip = ?")) {
                stmt.setString(1, uuid.toString());
                stmt.setString(2, ip);
                return stmt.executeQuery().next();
            } catch (SQLException e) {
                e.printStackTrace();
            }
            return false;
        });
    }

    public CompletableFuture<Void> addUserBlockedIp(UUID uuid, String ip) {
        return CompletableFuture.runAsync(() -> {
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement("INSERT INTO user_blocked_ips (uuid, ip, added_at) VALUES (?, ?, ?)")) {
                stmt.setString(1, uuid.toString());
                stmt.setString(2, ip);
                stmt.setLong(3, System.currentTimeMillis());
                stmt.executeUpdate();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        });
    }

    public CompletableFuture<List<String>> getUsersWhoBlockedIp(String ip) {
        return CompletableFuture.supplyAsync(() -> {
            List<String> list = new ArrayList<>();
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "SELECT p.nickname FROM user_blocked_ips u JOIN players p ON u.uuid = p.uuid WHERE u.ip = ?")) {
                stmt.setString(1, ip);
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    list.add(rs.getString("nickname"));
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
            return list;
        });
    }

    public CompletableFuture<List<com.example.secureip.models.MatchedUser>> getIpUsers(String ip) {
        return CompletableFuture.supplyAsync(() -> {
            List<com.example.secureip.models.MatchedUser> list = new ArrayList<>();
            try (Connection conn = db.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "SELECT p.uuid, p.nickname, MAX(h.login_time) as last_login " +
                         "FROM players p " +
                         "JOIN ip_history h ON p.uuid = h.uuid " +
                         "WHERE h.ip = ? " +
                         "GROUP BY p.uuid, p.nickname")) {
                stmt.setString(1, ip);
                ResultSet rs = stmt.executeQuery();
                while (rs.next()) {
                    list.add(new com.example.secureip.models.MatchedUser(
                            UUID.fromString(rs.getString("uuid")),
                            rs.getString("nickname"),
                            rs.getLong("last_login")
                    ));
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
            return list;
        });
    }
}
