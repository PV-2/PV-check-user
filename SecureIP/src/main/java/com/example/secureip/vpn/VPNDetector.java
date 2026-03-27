package com.example.secureip.vpn;

import com.example.secureip.SecureIPPlugin;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.CompletableFuture;

public class VPNDetector {
    private final SecureIPPlugin plugin;
    private final boolean enabled;
    private final String apiService;
    private final String apiKey;

    public VPNDetector(SecureIPPlugin plugin) {
        this.plugin = plugin;
        this.enabled = plugin.getConfig().getBoolean("vpn-check.enabled", true);
        this.apiService = plugin.getConfig().getString("vpn-check.api-service", "iphub").toLowerCase();
        this.apiKey = plugin.getConfig().getString("vpn-check.api-key", "");
    }

    public CompletableFuture<Boolean> isVPN(String ip) {
        return CompletableFuture.supplyAsync(() -> {
            if (!enabled || apiKey.isEmpty() || ip.equals("127.0.0.1") || ip.startsWith("192.168.") || ip.startsWith("10.")) {
                return false;
            }

            try {
                if (apiService.equals("iphub")) {
                    return checkIPHub(ip);
                } else if (apiService.equals("proxycheck")) {
                    return checkProxyCheck(ip);
                }
                // default or unknown API ignores
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to fetch VPN status for " + ip + ": " + e.getMessage());
            }
            return false;
        });
    }

    private boolean checkIPHub(String ip) throws Exception {
        URL url = java.net.URI.create("http://v2.api.iphub.info/ip/" + ip).toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("X-Key", apiKey);
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(3000);

        if (conn.getResponseCode() == 200) {
            JsonObject json = JsonParser.parseReader(new InputStreamReader(conn.getInputStream())).getAsJsonObject();
            int block = json.get("block").getAsInt();
            return block == 1; // 1 means hosting/vpn
        }
        return false;
    }

    private boolean checkProxyCheck(String ip) throws Exception {
        URL url = java.net.URI.create("http://proxycheck.io/v2/" + ip + "?key=" + apiKey + "&vpn=1").toURL();
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(3000);

        if (conn.getResponseCode() == 200) {
            JsonObject json = JsonParser.parseReader(new InputStreamReader(conn.getInputStream())).getAsJsonObject();
            if (json.has(ip)) {
                JsonObject ipData = json.getAsJsonObject(ip);
                if (ipData.has("proxy")) {
                    return ipData.get("proxy").getAsString().equalsIgnoreCase("yes");
                }
            }
        }
        return false;
    }
}
