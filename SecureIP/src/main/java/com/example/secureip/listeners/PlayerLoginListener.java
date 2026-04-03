package com.example.secureip.listeners;

import com.example.secureip.SecureIPPlugin;
import com.example.secureip.geoip.GeoIPService.GeoData;
import com.example.secureip.models.IPHistory;
import com.example.secureip.models.PlayerData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class PlayerLoginListener implements Listener {
    private final SecureIPPlugin plugin;

    public PlayerLoginListener(SecureIPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onAsyncPlayerPreLogin(AsyncPlayerPreLoginEvent event) {
        UUID uuid = event.getUniqueId();
        String ip = event.getAddress().getHostAddress();

        // 1. Firewall Check (Global)
        boolean isBlocked = plugin.getBlacklistManager().isBlocked(ip).join();
        if (isBlocked) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, "§cYour IP address is blacklisted.");
            return;
        }
        
        // 1.5 User-specific Block Check
        boolean isUserBlocked = plugin.getDatabaseManager().getQueries().isIpBlockedByUser(uuid, ip).join();
        if (isUserBlocked) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, "§cЭтот IP заблокирован для вашего аккаунта.");
            return;
        }

        // 2. Fetch Player Data & Handle First Login
        Optional<PlayerData> optPd = plugin.getDatabaseManager().getQueries().getPlayer(uuid).join();
        boolean isFirstLogin = !optPd.isPresent();
        PlayerData pd;
        if (!isFirstLogin) {
            pd = optPd.get();
            if (pd.isAccountLocked()) {
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, "§cYour account has been locked for security reasons.");
                return;
            }
        } else {
            pd = new PlayerData(uuid.toString(), event.getName(), null, 0, ip, false);
            plugin.getDatabaseManager().getQueries().savePlayer(pd);
            
            plugin.getLogger().info("First time login for " + event.getName() + "! Attempting to send registration event.");
            // Check for IP matches and if it was blocked by others
            List<com.example.secureip.models.MatchedUser> matched = plugin.getDatabaseManager().getQueries().getIpUsers(ip).join();
            List<String> blockers = plugin.getDatabaseManager().getQueries().getUsersWhoBlockedIp(ip).join();
            int outdatedDays = plugin.getConfig().getInt("security.outdated-days", 90);
            
            if (plugin.getDiscordManager() != null) {
                if (!blockers.isEmpty()) {
                    plugin.getLogger().info("Sending Warning Registration Event for " + event.getName());
                    plugin.getDiscordManager().sendWarningRegistrationEvent(event.getName(), ip, matched, blockers);
                } else {
                    plugin.getLogger().info("Sending basic Registration Event for " + event.getName());
                    plugin.getDiscordManager().sendRegistrationEvent(pd, ip, matched, outdatedDays);
                }
            } else {
                plugin.getLogger().warning("DiscordManager is NULL! Cannot send alert.");
            }
        }

        // 3. Trusted IP Check
        boolean isTrusted = plugin.getDatabaseManager().getQueries().isTrustedIp(uuid, ip).join();
        if (isTrusted) {
            plugin.getIpManager().setPlayerIp(uuid, ip);
            return; // Safe login
        }

        // 4. Fetch IP History and external APIs
        List<IPHistory> history = plugin.getDatabaseManager().getQueries().getIpHistory(uuid, 5).join();
        GeoData geo = plugin.getGeoIPService().getGeoData(ip).join();
        boolean isVpn = plugin.getVpnDetector().isVPN(ip).join();

        // 5. Risk Calculation
        int riskScore = plugin.getRiskAnalyzer().calculateRisk(ip, geo, isVpn, history);
        
        // 6. Save IP History
        plugin.getDatabaseManager().getQueries().addIpHistory(
                new IPHistory(uuid.toString(), ip, geo.country, geo.isp, System.currentTimeMillis(), riskScore, isVpn)
        );

        // Update player's last ip & generic risk score
        pd.setLastIp(ip);
        pd.setRiskScore(riskScore);
        plugin.getDatabaseManager().getQueries().savePlayer(pd);

        // 7. Handlers for High Risk
        if (plugin.getRiskAnalyzer().isHighRisk(riskScore)) {
            // Trigger Discord Alert
            if (plugin.getDiscordManager() != null) {
                plugin.getDiscordManager().sendSecurityAlert(uuid, event.getName(), ip, geo.country, riskScore);
                plugin.getDiscordManager().sendAdminAlert(event.getName(), ip, geo.country, riskScore);
            }

            boolean autoBlock = plugin.getConfig().getBoolean("security.auto-block", true);
            if (autoBlock) {
                event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, "§cSecurity Alert: Suspicious login detected. Check your Discord messages.");
                return;
            }
        }

        plugin.getIpManager().setPlayerIp(uuid, ip);
    }
}
