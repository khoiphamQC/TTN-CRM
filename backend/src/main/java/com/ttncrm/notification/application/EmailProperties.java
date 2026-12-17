package com.ttncrm.notification.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.email")
public class EmailProperties {

    private boolean rabbitmqEnabled = false;
    private boolean smtpEnabled = false;
    private boolean schedulerEnabled = false;
    private String fromAddress = "no-reply@ttncrm.local";
    private String frontendBaseUrl = "http://localhost:3000";
    private long relayPollMs = 5000L;
    private long reminderPollMs = 300000L;

    public boolean isRabbitmqEnabled() {
        return rabbitmqEnabled;
    }

    public void setRabbitmqEnabled(boolean rabbitmqEnabled) {
        this.rabbitmqEnabled = rabbitmqEnabled;
    }

    public boolean isSmtpEnabled() {
        return smtpEnabled;
    }

    public void setSmtpEnabled(boolean smtpEnabled) {
        this.smtpEnabled = smtpEnabled;
    }

    public boolean isSchedulerEnabled() {
        return schedulerEnabled;
    }

    public void setSchedulerEnabled(boolean schedulerEnabled) {
        this.schedulerEnabled = schedulerEnabled;
    }

    public String getFromAddress() {
        return fromAddress;
    }

    public void setFromAddress(String fromAddress) {
        this.fromAddress = fromAddress;
    }

    public String getFrontendBaseUrl() {
        return frontendBaseUrl;
    }

    public void setFrontendBaseUrl(String frontendBaseUrl) {
        this.frontendBaseUrl = frontendBaseUrl;
    }

    public long getRelayPollMs() {
        return relayPollMs;
    }

    public void setRelayPollMs(long relayPollMs) {
        this.relayPollMs = relayPollMs;
    }

    public long getReminderPollMs() {
        return reminderPollMs;
    }

    public void setReminderPollMs(long reminderPollMs) {
        this.reminderPollMs = reminderPollMs;
    }
}
