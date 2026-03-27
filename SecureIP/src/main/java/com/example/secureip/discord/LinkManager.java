package com.example.secureip.discord;

import com.example.secureip.SecureIPPlugin;
import com.example.secureip.models.PlayerData;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class LinkManager {
    private final SecureIPPlugin plugin;
    private final Map<String, UUID> linkCodes;

    public LinkManager(SecureIPPlugin plugin) {
        this.plugin = plugin;
        this.linkCodes = new ConcurrentHashMap<>();
    }

    public String generateCode(Player player) {
        // Generate a 6-character random alphanumeric code
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(ThreadLocalRandom.current().nextInt(chars.length())));
        }
        String code = sb.toString();
        linkCodes.put(code, player.getUniqueId());
        
        // Code expires or cleanup requires a task, keeping it simple here
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            linkCodes.remove(code, player.getUniqueId());
        }, 20L * 60 * 5); // 5 minutes

        return code;
    }

    public boolean linkAccount(String code, String discordId) {
        UUID uuid = linkCodes.remove(code);
        if (uuid != null) {
            Optional<PlayerData> optData = plugin.getDatabaseManager().getQueries().getPlayer(uuid).join();
            if (optData.isPresent()) {
                PlayerData pd = optData.get();
                pd.setDiscordId(discordId);
                plugin.getDatabaseManager().getQueries().savePlayer(pd);
                return true;
            }
        }
        return false;
    }
}
