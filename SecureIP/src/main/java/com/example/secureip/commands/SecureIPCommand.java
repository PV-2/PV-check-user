package com.example.secureip.commands;

import com.example.secureip.SecureIPPlugin;
import com.example.secureip.models.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

public class SecureIPCommand implements CommandExecutor {
    private final SecureIPPlugin plugin;

    public SecureIPCommand(SecureIPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage("§bSecureIP §7v" + plugin.getDescription().getVersion() + " §8- §fSecurity System");
            sender.sendMessage("§7/secureip link §8- §fПривязать Discord");
            if (sender.hasPermission("secureip.admin")) {
                sender.sendMessage("§7/secureip trust <player> <ip> §8- §fДобавить IP в доверенные");
                sender.sendMessage("§7/secureip blacklist <ip> §8- §fЗаблокировать IP");
                sender.sendMessage("§7/secureip info <player> §8- §fИнформация об игроке");
                sender.sendMessage("§7/secureip reload §8- §fПерезагрузить конфиг");
            }
            return true;
        }

        String sub = args[0].toLowerCase();

        if (sub.equals("dismiss_warning") && sender.hasPermission("secureip.admin")) {
            plugin.getConfig().set("admin-notices.discord-missing", false);
            plugin.saveConfig();
            sender.sendMessage("§a[SecureIP] Предупреждения о Discord отключены.");
            return true;
        }

        if (sub.equals("link")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("§cТолько для игроков.");
                return true;
            }
            Player p = (Player) sender;
            String code = plugin.getLinkManager().generateCode(p);
            p.sendMessage("§a[SecureIP] Ваш код привязки: §e" + code);
            p.sendMessage("§7Отправьте этот код боту в Discord для привязки аккаунта.");
            return true;
        }

        if (sub.equals("reload") && sender.hasPermission("secureip.reload")) {
            plugin.reloadConfig();
            sender.sendMessage("§a[SecureIP] Конфигурация перезагружена.");
            return true;
        }

        if (sub.equals("blacklist") && sender.hasPermission("secureip.blacklist")) {
            if (args.length < 2) {
                sender.sendMessage("§cИспользование: /secureip blacklist <ip>");
                return true;
            }
            String ip = args[1];
            plugin.getBlacklistManager().blockIp(ip, "Blocked via command by " + sender.getName());
            sender.sendMessage("§a[SecureIP] IP " + ip + " заблокирован.");
            return true;
        }

        if (sub.equals("trust") && sender.hasPermission("secureip.trust")) {
            if (args.length < 3) {
                sender.sendMessage("§cИспользование: /secureip trust <player> <ip>");
                return true;
            }
            String playerName = args[1];
            String ip = args[2];
            Player target = plugin.getServer().getPlayer(playerName);
            if (target == null) {
                sender.sendMessage("§cИгрок не найден онлайн, используйте UUID для оффлайн или зайдите позже.");
                return true; // Simple logic assuming online target for now.
            }
            plugin.getDatabaseManager().getQueries().addTrustedIp(target.getUniqueId(), ip).thenRun(() -> {
                sender.sendMessage("§a[SecureIP] IP " + ip + " добавлен в доверенные для " + target.getName());
            });
            return true;
        }

        if (sub.equals("info") && sender.hasPermission("secureip.info")) {
            if (args.length < 2) {
                sender.sendMessage("§cИспользование: /secureip info <player>");
                return true;
            }
            // Realistically we'd query by name, but Bukkit.getOfflinePlayer is blocking. 
            // We'll use getPlayer for online fast lookup.
            Player target = plugin.getServer().getPlayer(args[1]);
            if (target != null) {
                plugin.getDatabaseManager().getQueries().getPlayer(target.getUniqueId()).thenAccept(optPd -> {
                    if (optPd.isPresent()) {
                        PlayerData pd = optPd.get();
                        sender.sendMessage("§b--- Инфо " + pd.getNickname() + " ---");
                        sender.sendMessage("§7Risk Score: §c" + pd.getRiskScore());
                        sender.sendMessage("§7Last IP: §f" + pd.getLastIp());
                        sender.sendMessage("§7Account Locked: §f" + pd.isAccountLocked());
                        sender.sendMessage("§7Discord ID: §f" + pd.getDiscordId());
                    } else {
                        sender.sendMessage("§cДанные не найдены.");
                    }
                });
            } else {
                sender.sendMessage("§cИгрок не в сети.");
            }
            return true;
        }

        sender.sendMessage("§cНеизвестная команда.");
        return true;
    }
}
