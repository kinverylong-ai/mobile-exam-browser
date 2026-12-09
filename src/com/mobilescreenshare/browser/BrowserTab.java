package com.mobilescreenshare.browser;

import android.webkit.WebView;

public class BrowserTab {
    private final int id;
    private String title;
    private String url;
    private final boolean isIncognito;
    private final WebView webView;
    private final CustomWebViewClient webViewClient;
    private final CustomWebChromeClient webChromeClient;

    public BrowserTab(int id, String initialUrl, boolean isIncognito, WebView webView,
                      CustomWebViewClient webViewClient, CustomWebChromeClient webChromeClient) {
        this.id = id;
        this.url = initialUrl;
        this.title = isIncognito ? "Incognito Tab" : "New Tab";
        this.isIncognito = isIncognito;
        this.webView = webView;
        this.webViewClient = webViewClient;
        this.webChromeClient = webChromeClient;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return (title != null && !title.isEmpty()) ? title : (isIncognito ? "Incognito Tab" : "New Tab");
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getUrl() {
        return (url != null) ? url : "";
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public boolean isIncognito() {
        return isIncognito;
    }

    public WebView getWebView() {
        return webView;
    }

    public CustomWebViewClient getWebViewClient() {
        return webViewClient;
    }

    public CustomWebChromeClient getWebChromeClient() {
        return webChromeClient;
    }

    public void destroy() {
        try {
            if (isIncognito) {
                webView.clearCache(true);
                webView.clearHistory();
            }
            webView.destroy();
        } catch (Exception ignored) {}
    }
}
