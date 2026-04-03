package com.example.secureip.discord;

import com.example.secureip.SecureIPPlugin;
import com.example.secureip.models.PlayerData;
import com.example.secureip.models.MatchedUser;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;

import java.awt.Color;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class StandaloneDiscordIntegration extends ListenerAdapter implements DiscordManager {
    private final SecureIPPlugin plugin;
    private JDA standaloneJda;

    public StandaloneDiscordIntegration(SecureIPPlugin plugin) {
        this.plugin = plugin;
        String token = plugin.getConfig().getString("discord.bot-token", "");
        if (token != null && !token.isEmpty() && !token.equals("YOUR_BOT_TOKEN_HERE_IF_NO_DISCORDSRV")) {
            try {
                standaloneJda = JDABuilder.createDefault(token)
                        .enableIntents(GatewayIntent.DIRECT_MESSAGES)
                        .addEventListeners(this)
                        .build();
            } catch (Exception e) {
                plugin.getLogger().severe("Failed to initialize standalone JDA: " + e.getMessage());
            }
        } else {
            plugin.getLogger().warning("DiscordSRV is not installed and standalone Discord bot token is missing. Alerts will not be sent to Discord!");
        }
    }

    private List<TextChannel> getSecurityChannels() {
        if (standaloneJda == null) return java.util.Collections.emptyList();
        String channelRef = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        if (channelRef != null && channelRef.matches("\\d+")) {
            TextChannel c = standaloneJda.getTextChannelById(channelRef);
            if (c != null) return java.util.Collections.singletonList(c);
        }
        return standaloneJda.getTextChannelsByName(channelRef, true);
    }

    @Override
    public void sendSecurityAlert(UUID playerUuid, String nickname, String ip, String country, int score) {
        if (standaloneJda == null) return;
        getDiscordId(playerUuid).ifPresent(discordId -> {
            standaloneJda.retrieveUserById(discordId).queue(user -> {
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
                            .addActionRow(
                                    Button.success("secureip_trust:" + dataContext, "✅ Trust IP"),
                                    Button.danger("secureip_block:" + dataContext, "❌ Block IP"),
                                    Button.secondary("secureip_lock:" + dataContext, "🔒 Lock Account")
                            ).queue();
                });
            });
        });
    }

    @Override
    public void sendAdminAlert(String nickname, String ip, String country, int score) {
        for (TextChannel channel : getSecurityChannels()) {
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

    private String formatMatchedUsers(List<com.example.secureip.models.MatchedUser> matched, int outdatedDays) {
        if (matched.isEmpty()) return "Нет совпадений.";
        long threshold = System.currentTimeMillis() - (outdatedDays * 24L * 60L * 60L * 1000L);
        StringBuilder active = new StringBuilder();
        StringBuilder outdated = new StringBuilder();
        for (com.example.secureip.models.MatchedUser m : matched) {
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
    public void sendRegistrationEvent(PlayerData data, String ip, List<com.example.secureip.models.MatchedUser> matched, int outdatedDays) {
        List<TextChannel> channels = getSecurityChannels();
        if (channels.isEmpty()) {
            plugin.getLogger().warning("Could not find Discord channel with config name: " + plugin.getConfig().getString("discord.security-channel"));
            return;
        }
        for (TextChannel channel : channels) {
            plugin.getLogger().info("Found channel " + channel.getName() + " sending Registration Event...");
            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle("✅ Новая регистрация");
            embed.setDescription("**Игрок:** " + data.getNickname() + "\n" +
                    "**IP:** " + ip + "\n\n" +
                    "**Совпадения по IP:**\n" + formatMatchedUsers(matched, outdatedDays) + "\n\n" +
                    "#регистрация | " + data.getNickname());
            embed.setColor(Color.GREEN);
            channel.sendMessageEmbeds(embed.build()).queue(
                success -> plugin.getLogger().info("Successfully sent message to discord."),
                error -> plugin.getLogger().severe("Failed to send message to discord: " + error.getMessage())
            );
        }
    }

    @Override
    public void sendTrustEvent(String nickname, String ip) {
        for (TextChannel channel : getSecurityChannels()) {
            EmbedBuilder embed = new EmbedBuilder();
            embed.setTitle("✅ IP Добавлен в доверенные");
            embed.setDescription("Пользователь **" + nickname + "** доверил доступ к **" + ip + "**\n\n" +
                    "#доверие | " + nickname);
            embed.setColor(Color.CYAN);
            channel.sendMessageEmbeds(embed.build()).queue();
        }
    }

    @Override
    public void sendBlockEvent(String blockerNick, String ip, List<com.example.secureip.models.MatchedUser> matched) {
        for (TextChannel channel : getSecurityChannels()) {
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
    public void sendWarningRegistrationEvent(String newNick, String ip, List<com.example.secureip.models.MatchedUser> matched, List<String> blockedByNicks) {
        for (TextChannel channel : getSecurityChannels()) {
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
        try {
            return plugin.getDatabaseManager().getQueries().getPlayer(uuid).join()
                    .map(PlayerData::getDiscordId);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String componentId = event.getComponentId();
        if (componentId.startsWith("secureip_")) {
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
        for (TextChannel channel : getSecurityChannels()) {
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
        if (standaloneJda != null) {
            standaloneJda.shutdown();
        }
    }
}
