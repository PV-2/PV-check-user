package com.example.secureip.discord;

import java.util.UUID;

public interface DiscordManager {
    void sendSecurityAlert(UUID playerUuid, String nickname, String ip, String country, int score);
    void sendAdminAlert(String nickname, String ip, String country, int score);
    void shutdown();
}
