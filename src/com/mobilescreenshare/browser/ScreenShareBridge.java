package com.mobilescreenshare.browser;

import android.webkit.JavascriptInterface;
import android.util.Log;

public class ScreenShareBridge {
    private static final String TAG = "ScreenShareBridge";
    private final MainActivity mActivity;

    public ScreenShareBridge(MainActivity activity) {
        this.mActivity = activity;
    }

    @JavascriptInterface
    public boolean isScreenShareSupported() {
        return true;
    }

    @JavascriptInterface
    public boolean isSharingActive() {
        return ScreenCaptureService.isCapturing();
    }

    @JavascriptInterface
    public String getCurrentMode() {
        return mActivity.getCurrentMode().getKey();
    }

    @JavascriptInterface
    public void requestScreenCapture(final String origin) {
        Log.d(TAG, "requestScreenCapture received for origin: " + origin);
        mActivity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                mActivity.showScreenSharePrompt(origin);
            }
        });
    }

    @JavascriptInterface
    public void stopScreenCapture() {
        Log.d(TAG, "stopScreenCapture called from JavaScript");
        mActivity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                mActivity.stopScreenShare();
            }
        });
    }

    @JavascriptInterface
    public String getLatestFrameBase64() {
        return ScreenCaptureService.getLatestFrameBase64();
    }

    @JavascriptInterface
    public String getDisplayMetrics() {
        return mActivity.getDisplayMetricsJson();
    }

    @JavascriptInterface
    public void log(String message) {
        Log.i("WebLog", message);
    }
}
