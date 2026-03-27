package com.example.secureip.models;

public class IPHistory {
    private final String uuid;
    private final String ip;
    private final String country;
    private final String isp;
    private final long loginTime;
    private final int riskScore;
    private final boolean isVpn;

    public IPHistory(String uuid, String ip, String country, String isp, long loginTime, int riskScore, boolean isVpn) {
        this.uuid = uuid;
        this.ip = ip;
        this.country = country;
        this.isp = isp;
        this.loginTime = loginTime;
        this.riskScore = riskScore;
        this.isVpn = isVpn;
    }

    public String getUuid() { return uuid; }
    public String getIp() { return ip; }
    public String getCountry() { return country; }
    public String getIsp() { return isp; }
    public long getLoginTime() { return loginTime; }
    public int getRiskScore() { return riskScore; }
    public boolean isVpn() { return isVpn; }
}
