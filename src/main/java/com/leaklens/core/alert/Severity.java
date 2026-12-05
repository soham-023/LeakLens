package com.leaklens.core.alert;

public enum Severity {
    NONE, WATCH, MEDIUM, HIGH, CRITICAL;

    public boolean isAlert() {
        return this.ordinal() >= MEDIUM.ordinal();
    }
}
