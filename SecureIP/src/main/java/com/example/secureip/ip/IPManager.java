package com.example.secureip.ip;

import com.example.secureip.SecureIPPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class IPManager {
    private final SecureIPPlugin plugin;
    private final Map<UUID, String> playerCurrentIp;

    public IPManager(SecureIPPlugin plugin) {
        this.plugin = plugin;
        this.playerCurrentIp = new ConcurrentHashMap<>();
    }
    
    public void setPlayerIp(UUID uuid, String ip) {
        playerCurrentIp.put(uuid, ip);
    }
    
    public String getPlayerIp(UUID uuid) {
        return playerCurrentIp.get(uuid);
    }
    
    public void removePlayer(UUID uuid) {
        playerCurrentIp.remove(uuid);
    }
}
