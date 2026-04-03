package com.example.secureip.discord;

import java.util.UUID;

public interface DiscordManager {
    void sendSecurityAlert(UUID playerUuid, String nickname, String ip, String country, int score);
    void sendAdminAlert(String nickname, String ip, String country, int score);
    void sendRegistrationEvent(com.example.secureip.models.PlayerData data, String ip, java.util.List<com.example.secureip.models.MatchedUser> matched, int outdatedDays);
    void sendTrustEvent(String nickname, String ip);
    void sendBlockEvent(String blockerNick, String ip, java.util.List<com.example.secureip.models.MatchedUser> matched);
    void sendWarningRegistrationEvent(String newNick, String ip, java.util.List<com.example.secureip.models.MatchedUser> matched, java.util.List<String> blockedByNicks);
    void shutdown();
}
