package com.mobilescreenshare.browser;

public enum BrowserMode {
    EXAM("Exam Mode", "DevTools locked for proctored testing", true),
    PRACTICE("Practice Mode", "DevTools enabled for inspection & debugging", false);

    private final String title;
    private final String description;
    private final boolean isExam;

    BrowserMode(String title, String description, boolean isExam) {
        this.title = title;
        this.description = description;
        this.isExam = isExam;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public boolean isExam() {
        return isExam;
    }

    public String getKey() {
        return isExam ? "exam" : "practice";
    }

    public static BrowserMode fromKey(String key) {
        if ("practice".equalsIgnoreCase(key)) {
            return PRACTICE;
        }
        return EXAM;
    }
}
