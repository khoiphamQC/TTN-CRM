package com.ttncrm.notification.application;

public interface EmailDispatchPort {

    boolean isAsyncQueue();

    void dispatch(EmailJobMessage message);
}
