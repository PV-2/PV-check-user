package com.example.secureip.models;

import java.util.UUID;

public class MatchedUser {
    private final UUID uuid;
    private final String nickname;
    private final long lastLoginTime;

    public MatchedUser(UUID uuid, String nickname, long lastLoginTime) {
        this.uuid = uuid;
        this.nickname = nickname;
        this.lastLoginTime = lastLoginTime;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getNickname() {
        return nickname;
    }

    public long getLastLoginTime() {
        return lastLoginTime;
    }
}
