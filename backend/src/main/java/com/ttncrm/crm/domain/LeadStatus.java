package com.ttncrm.crm.domain;

public enum LeadStatus {
    NEW,
    CONTACTED,
    QUALIFIED,
    CONVERTED,
    DISQUALIFIED;

    public boolean isEditable() {
        return this != CONVERTED && this != DISQUALIFIED;
    }
}
