package com.example.secureip.models;

public class PlayerData {
    private final String uuid;
    private String nickname;
    private String discordId;
    private int riskScore;
    private String lastIp;
    private boolean accountLocked;

    public PlayerData(String uuid, String nickname, String discordId, int riskScore, String lastIp, boolean accountLocked) {
        this.uuid = uuid;
        this.nickname = nickname;
        this.discordId = discordId;
        this.riskScore = riskScore;
        this.lastIp = lastIp;
        this.accountLocked = accountLocked;
    }

    public String getUuid() { return uuid; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getDiscordId() { return discordId; }
    public void setDiscordId(String discordId) { this.discordId = discordId; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public String getLastIp() { return lastIp; }
    public void setLastIp(String lastIp) { this.lastIp = lastIp; }
    public boolean isAccountLocked() { return accountLocked; }
    public void setAccountLocked(boolean accountLocked) { this.accountLocked = accountLocked; }
}
