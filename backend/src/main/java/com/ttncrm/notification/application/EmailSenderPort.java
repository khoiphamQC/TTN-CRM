package com.ttncrm.notification.application;

public interface EmailSenderPort {

    void sendHtml(String to, String subject, String htmlBody);
}
