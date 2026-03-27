package com.example.secureip.listeners;

import com.example.secureip.SecureIPPlugin;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerJoinQuitListener implements Listener {
    private final SecureIPPlugin plugin;

    public PlayerJoinQuitListener(SecureIPPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("secureip.admin")) {
            boolean useDiscord = plugin.getConfig().getBoolean("discord.use-discordsrv", true);
            boolean showWarning = plugin.getConfig().getBoolean("admin-notices.discord-missing", true);
            
            if (useDiscord && showWarning && plugin.getServer().getPluginManager().getPlugin("DiscordSRV") == null) {
                TextComponent warning = new TextComponent("§e⚠ SecureIP Notice\n§cDiscordSRV не установлен.\n§fДля безопасности игроков рекомендуется включить Discord verification.\n");
                TextComponent button = new TextComponent("§8[ §cНе присылать больше §8]");
                button.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/secureip dismiss_warning"));
                player.spigot().sendMessage(warning, button);
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        plugin.getIpManager().removePlayer(event.getPlayer().getUniqueId());
    }
}
