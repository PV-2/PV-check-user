package com.example.secureip.discord;

import com.example.secureip.SecureIPPlugin;
import com.example.secureip.models.PlayerData;
import com.example.secureip.models.MatchedUser;
import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.dependencies.jda.api.JDA;
import github.scarsz.discordsrv.dependencies.jda.api.entities.TextChannel;
import github.scarsz.discordsrv.dependencies.jda.api.events.interaction.ButtonClickEvent;
import github.scarsz.discordsrv.dependencies.jda.api.hooks.ListenerAdapter;
import github.scarsz.discordsrv.dependencies.jda.api.interactions.components.Button;
import github.scarsz.discordsrv.dependencies.jda.api.EmbedBuilder;
import github.scarsz.discordsrv.dependencies.jda.api.events.message.MessageReceivedEvent;

import java.awt.Color;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class DiscordSrvIntegration extends ListenerAdapter implements DiscordManager {
    private final SecureIPPlugin plugin;

    public DiscordSrvIntegration(SecureIPPlugin plugin) {
        this.plugin = plugin;
        try {
            if (DiscordSRV.isReady) {
                DiscordSRV.getPlugin().getJda().addEventListener(this);
            }
        } catch (Exception ignored) { }
    }

    @Override
    public void sendSecurityAlert(UUID playerUuid, String nickname, String ip, String country, int score) {
        getDiscordId(playerUuid).ifPresent(discordId -> {
            JDA jda = DiscordSRV.getPlugin().getJda();
            if (jda != null) {
                jda.retrieveUserById(discordId).queue(user -> {
                    user.openPrivateChannel().queue(channel -> {
                        EmbedBuilder embed = new EmbedBuilder();
                        embed.setTitle("⚠ SecureIP Security Alert");
                        embed.setDescription("Обнаружен вход с нового IP.\n\n" +
                                "**Игрок:** " + nickname + "\n" +
                                "**IP:** " + ip + "\n" +
                                "**Страна:** " + country + "\n" +
                                "**Risk Score:** " + score + "\n\n" +
                                "Доверяете ли вы этому IP?");
                        embed.setColor(Color.RED);

                        String dataContext = playerUuid.toString() + ":" + ip;
                        channel.sendMessageEmbeds(embed.build())
                                .setActionRow(
                                        Button.success("secureip_trust:" + dataContext, "✅ Trust IP"),
                                        Button.danger("secureip_block:" + dataContext, "❌ Block IP"),
                                        Button.secondary("secureip_lock:" + dataContext, "🔒 Lock Account")
                                ).queue();
                    });
                });
            }
        });
    }
    
    @Override
    public void sendAdminAlert(String nickname, String ip, String country, int score) {
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        JDA jda = DiscordSRV.getPlugin().getJda();
        if (jda != null) {
            for (TextChannel channel : jda.getTextChannelsByName(channelName, true)) {
                EmbedBuilder embed = new EmbedBuilder();
                embed.setTitle("🚨 Suspicious activity detected");
                embed.setDescription("**Player:** " + nickname + "\n" +
                        "**IP:** " + ip + "\n" +
                        "**Country:** " + country + "\n" +
                        "**Risk score:** " + score);
                embed.setColor(Color.ORANGE);
                channel.sendMessageEmbeds(embed.build()).queue();
            }
        }
    }

    private String formatMatchedUsers(List<MatchedUser> matched, int outdatedDays) {
        if (matched.isEmpty()) return "Нет совпадений.";
        long threshold = System.currentTimeMillis() - (outdatedDays * 24L * 60L * 60L * 1000L);
        StringBuilder active = new StringBuilder();
        StringBuilder outdated = new StringBuilder();
        for (MatchedUser m : matched) {
            String entry = m.getNickname();
            if (m.getLastLoginTime() < threshold) {
                long diff = System.currentTimeMillis() - m.getLastLoginTime();
                long days = diff / (24L * 60L * 60L * 1000L);
                outdated.append(entry).append(" | не заходил ").append(days).append(" дн.\n");
            } else {
                active.append(entry).append("\n");
            }
        }
        StringBuilder result = new StringBuilder();
        if (active.length() > 0) {
            result.append("**Активные:**\n").append(active.toString());
        }
        if (outdated.length() > 0) {
            result.append("\n**Устаревшие:**\n").append(outdated.toString());
        }
        return result.toString();
    }

    @Override
    public void sendRegistrationEvent(PlayerData data, String ip, List<MatchedUser> matched, int outdatedDays) {
        if (!DiscordSRV.isReady) return;
        JDA jda = DiscordSRV.getPlugin().getJda();
        if (jda == null) return;
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        for (TextChannel channel : jda.getTextChannelsByName(channelName, true)) {
            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle("✅ Новая регистрация");
            embed.setDescription("**Игрок:** " + data.getNickname() + "\n" +
                    "**IP:** " + ip + "\n\n" +
                    "**Совпадения по IP:**\n" + formatMatchedUsers(matched, outdatedDays) + "\n\n" +
                    "#регистрация | " + data.getNickname());
            embed.setColor(Color.GREEN);
            channel.sendMessageEmbeds(embed.build()).queue();
        }
    }

    @Override
    public void sendTrustEvent(String nickname, String ip) {
        if (!DiscordSRV.isReady) return;
        JDA jda = DiscordSRV.getPlugin().getJda();
        if (jda == null) return;
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        for (TextChannel channel : jda.getTextChannelsByName(channelName, true)) {
            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle("✅ IP Добавлен в доверенные");
            embed.setDescription("Пользователь **" + nickname + "** доверил доступ к **" + ip + "**\n\n" +
                    "#доверие | " + nickname);
            embed.setColor(Color.CYAN);
            channel.sendMessageEmbeds(embed.build()).queue();
        }
    }

    @Override
    public void sendBlockEvent(String blockerNick, String ip, List<MatchedUser> matched) {
        if (!DiscordSRV.isReady) return;
        JDA jda = DiscordSRV.getPlugin().getJda();
        if (jda == null) return;
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        for (TextChannel channel : jda.getTextChannelsByName(channelName, true)) {
            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle("❌ Доступ запрещен");
            int outdatedDays = plugin.getConfig().getInt("security.outdated-days", 90);
            embed.setDescription("Пользователь **" + blockerNick + "** запретил доступ к своему аккаунту на **" + ip + "**\n\n" +
                    "Совпадения по IP:\n" + formatMatchedUsers(matched, outdatedDays) + "\n\n" +
                    "#блокировка | " + blockerNick + (matched.isEmpty() ? "" : " --> " + matched.get(0).getNickname() + (matched.size() > 1 ? " и др." : "")));
            embed.setColor(Color.RED);
            channel.sendMessageEmbeds(embed.build()).queue();
        }
    }

    @Override
    public void sendWarningRegistrationEvent(String newNick, String ip, List<MatchedUser> matched, List<String> blockedByNicks) {
        if (!DiscordSRV.isReady) return;
        JDA jda = DiscordSRV.getPlugin().getJda();
        if (jda == null) return;
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        for (TextChannel channel : jda.getTextChannelsByName(channelName, true)) {
            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle("🚨 Подозрительная регистрация (IP заблокирован)");
            int outdatedDays = plugin.getConfig().getInt("security.outdated-days", 90);
            embed.setDescription("Был зарегистрирован пользователь **" + newNick + "** с подозрительным IP: **" + ip + "**\n" +
                    "Ранее этот IP был заблокирован пользователями: " + String.join(", ", blockedByNicks) + "\n\n" +
                    "Совпадения по IP:\n" + formatMatchedUsers(matched, outdatedDays) + "\n\n" +
                    "#регистрация | " + newNick);
            embed.setColor(Color.ORANGE);
            channel.sendMessageEmbeds(embed.build()).queue();
        }
    }

    private Optional<String> getDiscordId(UUID uuid) {
        if (DiscordSRV.isReady) {
            String id = DiscordSRV.getPlugin().getAccountLinkManager().getDiscordId(uuid);
            if (id != null) return Optional.of(id);
        }
        
        try {
            return plugin.getDatabaseManager().getQueries().getPlayer(uuid).join()
                    .map(PlayerData::getDiscordId);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public void onButtonClick(ButtonClickEvent event) {
        String componentId = event.getComponentId();
        if (componentId != null && componentId.startsWith("secureip_")) {
            String[] parts = componentId.split(":", 2);
            String action = parts[0];
            String[] dataParts = parts[1].split(":", 2);
            UUID uuid = UUID.fromString(dataParts[0]);
            String ip = dataParts[1];

            if (action.equals("secureip_trust")) {
                plugin.getDatabaseManager().getQueries().addTrustedIp(uuid, ip).thenRun(() -> {
                    plugin.getDatabaseManager().getQueries().getPlayer(uuid).thenAccept(opt -> {
                        String nick = opt.isPresent() ? opt.get().getNickname() : uuid.toString();
                        event.reply("✅ IP-адрес " + ip + " успешно добавлен в доверенные.").queue();
                        sendTrustEvent(nick, ip);
                    });
                });
            } else if (action.equals("secureip_block")) {
                plugin.getDatabaseManager().getQueries().addUserBlockedIp(uuid, ip).thenRun(() -> {
                    plugin.getDatabaseManager().getQueries().getPlayer(uuid).thenAccept(opt -> {
                        String nick = opt.isPresent() ? opt.get().getNickname() : uuid.toString();
                        plugin.getDatabaseManager().getQueries().getIpUsers(ip).thenAccept(matched -> {
                            event.reply("❌ IP-адрес " + ip + " заблокирован.").queue();
                            sendBlockEvent(nick, ip, matched);
                        });
                    });
                });
            } else if (action.equals("secureip_lock")) {
                plugin.getDatabaseManager().getQueries().getPlayer(uuid).thenAccept(opt -> {
                   if (opt.isPresent()) {
                       PlayerData pd = opt.get();
                       pd.setAccountLocked(true);
                       plugin.getDatabaseManager().getQueries().savePlayer(pd);
                       event.reply("🔒 Аккаунт " + pd.getNickname() + " заблокирован!").queue();
                       logActionToChannel("🔒 Администратор <@" + event.getUser().getId() + "> **заблокировал аккаунт** игрока `" + pd.getNickname() + "` (`" + uuid + "`).");
                   } 
                });
            }
        }
    }

    private void logActionToChannel(String message) {
        if (!DiscordSRV.isReady) return;
        JDA jda = DiscordSRV.getPlugin().getJda();
        if (jda == null) return;
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        for (TextChannel channel : jda.getTextChannelsByName(channelName, true)) {
            channel.sendMessage(message).queue();
        }
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) return;
        
        String content = event.getMessage().getContentRaw().trim();
        String code = content;
        
        if (content.toLowerCase().startsWith("!link ")) {
            code = content.substring(6).trim();
        }
        
        if (code.matches("^[A-Z0-9]{6}$")) {
            boolean success = plugin.getLinkManager().linkAccount(code, event.getAuthor().getId());
            if (success) {
                event.getChannel().sendMessage("✅ Аккаунт успешно привязан! (Для подтверждения используйте /secureip info)").queue();
            } else {
                event.getChannel().sendMessage("❌ Неверный код или срок его действия истек! Сгенерируйте новый: `/secureip link`").queue();
            }
        } else if (content.toLowerCase().startsWith("!link")) {
            event.getChannel().sendMessage("❌ Использование: `!link <код>` (код состоит из 6 символов)").queue();
        }
    }

    @Override
    public void shutdown() {
        if (DiscordSRV.isReady) {
            try {
                DiscordSRV.getPlugin().getJda().removeEventListener(this);
            } catch (Exception ignored) {}
        }
    }
}
