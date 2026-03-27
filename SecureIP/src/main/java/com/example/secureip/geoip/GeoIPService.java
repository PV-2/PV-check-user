package com.example.secureip.geoip;

import com.example.secureip.SecureIPPlugin;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.CompletableFuture;

public class GeoIPService {
    private final SecureIPPlugin plugin;
    private final boolean enabled;

    public GeoIPService(SecureIPPlugin plugin) {
        this.plugin = plugin;
        this.enabled = plugin.getConfig().getBoolean("geoip.enabled", true);
    }

    public CompletableFuture<GeoData> getGeoData(String ip) {
        return CompletableFuture.supplyAsync(() -> {
            if (!enabled || ip.equals("127.0.0.1") || ip.startsWith("192.168.") || ip.startsWith("10.")) {
                return new GeoData("Unknown", "Unknown", "Local Network");
            }

            try {
                URL url = java.net.URI.create("http://ip-api.com/json/" + ip + "?fields=country,city,isp").toURL();
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(3000);
                conn.setReadTimeout(3000);

                if (conn.getResponseCode() == 200) {
                    JsonObject json = JsonParser.parseReader(new InputStreamReader(conn.getInputStream())).getAsJsonObject();
                    String country = json.has("country") ? json.get("country").getAsString() : "Unknown";
                    String city = json.has("city") ? json.get("city").getAsString() : "Unknown";
                    String isp = json.has("isp") ? json.get("isp").getAsString() : "Unknown";
                    return new GeoData(country, city, isp);
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to fetch GeoIP for " + ip + ": " + e.getMessage());
            }
            return new GeoData("Unknown", "Unknown", "Unknown");
        });
    }

    public static class GeoData {
        public final String country;
        public final String city;
        public final String isp;

        public GeoData(String country, String city, String isp) {
            this.country = country;
            this.city = city;
            this.isp = isp;
        }
    }
}
