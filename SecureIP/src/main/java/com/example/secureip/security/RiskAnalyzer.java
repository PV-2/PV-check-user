package com.example.secureip.security;

import com.example.secureip.SecureIPPlugin;
import com.example.secureip.geoip.GeoIPService.GeoData;
import com.example.secureip.models.IPHistory;

import java.util.List;

public class RiskAnalyzer {
    private final SecureIPPlugin plugin;
    private final boolean enabled;
    private final int newIpScore = 30;
    private final int newCountryScore = 20;
    private final int newIspScore = 10;
    private final int vpnScore = 40;

    public RiskAnalyzer(SecureIPPlugin plugin) {
        this.plugin = plugin;
        this.enabled = plugin.getConfig().getBoolean("security.enable-risk-system", true);
    }

    public int calculateRisk(String ip, GeoData geoData, boolean isVpn, List<IPHistory> history) {
        if (!enabled) return 0;
        if (history == null || history.isEmpty()) return 0; // First time playing, maybe a baseline risk? Or 0

        int risk = 0;
        
        boolean seenIp = false;
        boolean seenCountry = false;
        boolean seenIsp = false;

        for (IPHistory past : history) {
            if (past.getIp().equals(ip)) seenIp = true;
            if (past.getCountry().equalsIgnoreCase(geoData.country)) seenCountry = true;
            if (past.getIsp().equalsIgnoreCase(geoData.isp)) seenIsp = true;
        }

        if (!seenIp) risk += newIpScore;
        if (!seenCountry) risk += newCountryScore;
        if (!seenIsp) risk += newIspScore;
        if (isVpn) risk += vpnScore;

        return risk;
    }

    public boolean isHighRisk(int score) {
        return score > plugin.getConfig().getInt("security.max-risk-score", 60);
    }
}
