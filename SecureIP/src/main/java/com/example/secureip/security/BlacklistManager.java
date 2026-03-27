package com.example.secureip.security;

import com.example.secureip.SecureIPPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.concurrent.CompletableFuture;

public class BlacklistManager {
    private final SecureIPPlugin plugin;

    public BlacklistManager(SecureIPPlugin plugin) {
        this.plugin = plugin;
    }

    public CompletableFuture<Void> blockIp(String ip, String reason) {
        return plugin.getDatabaseManager().getQueries().addBlacklistIp(ip, reason).thenRun(() -> {
            // Kick all players currently online with this IP
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    if (player.getAddress() != null && player.getAddress().getAddress().getHostAddress().equals(ip)) {
                        player.kickPlayer("§cYour IP address has been blocked for security reasons.");
                    }
                }
            });
        });
    }

    public CompletableFuture<Boolean> isBlocked(String ip) {
        return plugin.getDatabaseManager().getQueries().isBlacklisted(ip);
    }
}
