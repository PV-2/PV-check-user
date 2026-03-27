package com.example.secureip;

import com.example.secureip.database.DatabaseManager;
import com.example.secureip.discord.DiscordManager;
import com.example.secureip.discord.DiscordSrvIntegration;
import com.example.secureip.discord.StandaloneDiscordIntegration;
import com.example.secureip.discord.LinkManager;
import com.example.secureip.geoip.GeoIPService;
import com.example.secureip.ip.IPManager;
import com.example.secureip.listeners.PlayerJoinQuitListener;
import com.example.secureip.listeners.PlayerLoginListener;
import com.example.secureip.security.BlacklistManager;
import com.example.secureip.security.RiskAnalyzer;
import com.example.secureip.vpn.VPNDetector;
import com.example.secureip.commands.SecureIPCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Logger;

public class SecureIPPlugin extends JavaPlugin {

    private static SecureIPPlugin instance;
    
    private DatabaseManager databaseManager;
    private IPManager ipManager;
    private GeoIPService geoIPService;
    private VPNDetector vpnDetector;
    private RiskAnalyzer riskAnalyzer;
    private BlacklistManager blacklistManager;
    private DiscordManager discordManager;
    private LinkManager linkManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        Logger logger = getLogger();
        logger.info("Initializing SecureIP...");

        // Initialize Managers
        this.databaseManager = new DatabaseManager(this);
        this.databaseManager.connect();
        
        this.ipManager = new IPManager(this);
        this.geoIPService = new GeoIPService(this);
        this.vpnDetector = new VPNDetector(this);
        this.riskAnalyzer = new RiskAnalyzer(this);
        this.blacklistManager = new BlacklistManager(this);
        
        if (getConfig().getBoolean("discord.use-discordsrv", true) && getServer().getPluginManager().isPluginEnabled("DiscordSRV")) {
            this.discordManager = new DiscordSrvIntegration(this);
        } else {
            this.discordManager = new StandaloneDiscordIntegration(this);
        }
        this.linkManager = new LinkManager(this);

        // Register Listeners
        getServer().getPluginManager().registerEvents(new PlayerLoginListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerJoinQuitListener(this), this);

        // Register Commands
        getCommand("secureip").setExecutor(new SecureIPCommand(this));

        logger.info("SecureIP enabled successfully!");
    }

    @Override
    public void onDisable() {
        getLogger().info("Disabling SecureIP...");
        
        if (discordManager != null) {
            discordManager.shutdown();
        }
        
        if (databaseManager != null) {
            databaseManager.disconnect();
        }
    }

    public static SecureIPPlugin getInstance() {
        return instance;
    }

    public DatabaseManager getDatabaseManager() { return databaseManager; }
    public IPManager getIpManager() { return ipManager; }
    public GeoIPService getGeoIPService() { return geoIPService; }
    public VPNDetector getVpnDetector() { return vpnDetector; }
    public RiskAnalyzer getRiskAnalyzer() { return riskAnalyzer; }
    public BlacklistManager getBlacklistManager() { return blacklistManager; }
    public DiscordManager getDiscordManager() { return discordManager; }
    public LinkManager getLinkManager() { return linkManager; }
}
