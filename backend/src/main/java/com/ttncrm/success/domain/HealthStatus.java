package com.ttncrm.success.domain;

public enum HealthStatus {
    HEALTHY,
    AT_RISK,
    CRITICAL;

    public static HealthStatus fromScore(int score) {
        if (score >= 75) {
            return HEALTHY;
        }
        if (score >= 50) {
            return AT_RISK;
        }
        return CRITICAL;
    }
}
