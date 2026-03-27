package com.example.secureip.discord;

import com.example.secureip.SecureIPPlugin;
import com.example.secureip.models.PlayerData;
import github.scarsz.discordsrv.DiscordSRV;
import github.scarsz.discordsrv.dependencies.jda.api.JDA;
import github.scarsz.discordsrv.dependencies.jda.api.JDABuilder;
import github.scarsz.discordsrv.dependencies.jda.api.entities.User;
import github.scarsz.discordsrv.dependencies.jda.api.entities.TextChannel;
import github.scarsz.discordsrv.dependencies.jda.api.events.interaction.ButtonClickEvent;
import github.scarsz.discordsrv.dependencies.jda.api.hooks.ListenerAdapter;
import github.scarsz.discordsrv.dependencies.jda.api.interactions.components.Button;
import github.scarsz.discordsrv.dependencies.jda.api.EmbedBuilder;
import github.scarsz.discordsrv.dependencies.jda.api.requests.GatewayIntent;

import java.awt.Color;
import java.util.Optional;
import java.util.UUID;

public class DiscordSecurityManager extends ListenerAdapter {
    private final SecureIPPlugin plugin;
    private final boolean useDiscordSRV;
    private JDA standaloneJda;

    public DiscordSecurityManager(SecureIPPlugin plugin) {
        this.plugin = plugin;
        this.useDiscordSRV = plugin.getConfig().getBoolean("discord.use-discordsrv", true);

        if (!useDiscordSRV) {
            String token = plugin.getConfig().getString("discord.bot-token", "");
            if (!token.isEmpty() && !token.equals("YOUR_BOT_TOKEN_HERE_IF_NO_DISCORDSRV")) {
                try {
                    standaloneJda = JDABuilder.createDefault(token)
                            .enableIntents(GatewayIntent.DIRECT_MESSAGES)
                            .addEventListeners(this)
                            .build();
                } catch (Exception e) {
                    plugin.getLogger().severe("Failed to initialize standalone JDA: " + e.getMessage());
                }
            }
        } else {
            // Register listener to DiscordSRV JDA when it's ready.
            // Simplified for this example, usually requires waiting for DiscordSRV reload event.
            try {
                if (DiscordSRV.isReady) {
                    DiscordSRV.getPlugin().getJda().addEventListener(this);
                }
            } catch (Exception e) {
                // Not ready yet or error
            }
        }
    }

    public void sendSecurityAlert(UUID playerUuid, String nickname, String ip, String country, int score) {
        getDiscordId(playerUuid).ifPresent(discordId -> {
            JDA jda = getJda();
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
    
    public void sendAdminAlert(String nickname, String ip, String country, int score) {
        String channelName = plugin.getConfig().getString("discord.security-channel", "security-alerts");
        JDA jda = getJda();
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

    private Optional<String> getDiscordId(UUID uuid) {
        if (useDiscordSRV && DiscordSRV.isReady) {
            String id = DiscordSRV.getPlugin().getAccountLinkManager().getDiscordId(uuid);
            if (id != null) return Optional.of(id);
        }
        
        // Check database if standalone or DiscordSRV failed
        try {
            return plugin.getDatabaseManager().getQueries().getPlayer(uuid).join()
                    .map(PlayerData::getDiscordId);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private JDA getJda() {
        if (useDiscordSRV && DiscordSRV.isReady) {
            return DiscordSRV.getPlugin().getJda();
        }
        return standaloneJda;
    }

    @Override
    public void onButtonClick(ButtonClickEvent event) {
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
                });
            } else if (action.equals("secureip_block")) {
                plugin.getBlacklistManager().blockIp(ip, "Blocked via Discord by user " + uuid).thenRun(() -> {
                    event.reply("❌ IP-адрес " + ip + " заблокирован.").queue();
                });
            } else if (action.equals("secureip_lock")) {
                plugin.getDatabaseManager().getQueries().getPlayer(uuid).thenAccept(opt -> {
                   if (opt.isPresent()) {
                       PlayerData pd = opt.get();
                       pd.setAccountLocked(true);
                       plugin.getDatabaseManager().getQueries().savePlayer(pd);
                       event.reply("🔒 Аккаунт " + pd.getNickname() + " заблокирован!").queue();
                   } 
                });
            }
        }
    }

    public void shutdown() {
        if (standaloneJda != null) {
            standaloneJda.shutdown();
        }
    }
}
