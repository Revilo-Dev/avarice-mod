package com.revilodev.avarice.room;

public final class LayoutFailure extends IllegalArgumentException {
    private final String report;
    public LayoutFailure(String message, String report) {
        super(message);
        this.report = report;
    }
    public String report() { return report; }
}
