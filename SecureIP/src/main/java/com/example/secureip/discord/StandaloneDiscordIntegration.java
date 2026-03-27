package com.example.secureip.discord;

import com.example.secureip.SecureIPPlugin;
import com.example.secureip.models.PlayerData;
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
        if (standaloneJda == null) return;
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        for (TextChannel channel : standaloneJda.getTextChannelsByName(channelName, true)) {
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
                    event.reply("✅ IP-адрес " + ip + " успешно добавлен в доверенные.").queue();
                    logActionToChannel("✅ Администратор <@" + event.getUser().getId() + "> добавил IP `" + ip + "` в доверенные для игрока с UUID `" + uuid + "`.");
                });
            } else if (action.equals("secureip_block")) {
                plugin.getBlacklistManager().blockIp(ip, "Blocked via Discord by user " + uuid).thenRun(() -> {
                    event.reply("❌ IP-адрес " + ip + " заблокирован.").queue();
                    logActionToChannel("❌ Администратор <@" + event.getUser().getId() + "> **заблокировал** IP `" + ip + "` (UUID: `" + uuid + "`).");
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
        if (standaloneJda == null) return;
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        for (TextChannel channel : standaloneJda.getTextChannelsByName(channelName, true)) {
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
