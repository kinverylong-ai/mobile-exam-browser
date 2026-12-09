package com.mobilescreenshare.browser;

public class HistoryItem {
    private final long id;
    private final String title;
    private final String url;
    private final long timestamp;

    public HistoryItem(long id, String title, String url, long timestamp) {
        this.id = id;
        this.title = title;
        this.url = url;
        this.timestamp = timestamp;
    }

    public long getId() {
        return id;
    }

    public String getTitle() {
        if (title != null && !title.trim().isEmpty()) {
            return title.trim();
        }
        return (url != null) ? url : "Untitled";
    }

    public String getUrl() {
        return (url != null) ? url : "";
    }

    public long getTimestamp() {
        return timestamp;
    }
}
