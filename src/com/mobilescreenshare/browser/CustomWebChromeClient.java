package com.mobilescreenshare.browser;

import android.Manifest;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Message;
import android.util.Log;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.net.Uri;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.ProgressBar;

import java.util.ArrayList;
import java.util.List;

public class CustomWebChromeClient extends WebChromeClient {
    private static final String TAG = "CustomWebChromeClient";
    private final MainActivity mActivity;
    private final ProgressBar mProgressBar;
    private final boolean mIsIncognito;

    @Override
    public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
        Log.d(TAG, "onShowFileChooser invoked");
        return mActivity.openFileChooser(filePathCallback, fileChooserParams);
    }

    public void openFileChooser(ValueCallback<Uri> uploadMsg, String acceptType, String capture) {
        Log.d(TAG, "openFileChooser legacy invoked");
        mActivity.openLegacyFileChooser(uploadMsg, acceptType);
    }

    public void openFileChooser(ValueCallback<Uri> uploadMsg, String acceptType) {
        openFileChooser(uploadMsg, acceptType, "");
    }

    public void openFileChooser(ValueCallback<Uri> uploadMsg) {
        openFileChooser(uploadMsg, "", "");
    }

    public CustomWebChromeClient(MainActivity activity, ProgressBar progressBar) {
        this(activity, progressBar, false);
    }

    public CustomWebChromeClient(MainActivity activity, ProgressBar progressBar, boolean isIncognito) {
        this.mActivity = activity;
        this.mProgressBar = progressBar;
        this.mIsIncognito = isIncognito;
    }

    @Override
    public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
        Log.d(TAG, "onCreateWindow: isDialog=" + isDialog + " isUserGesture=" + isUserGesture);
        try {
            WebView newWebView = mActivity.createWebViewForNewWindow(mIsIncognito);
            if (newWebView == null) return false;
            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(newWebView);
            resultMsg.sendToTarget();
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error creating window for popup", e);
            return false;
        }
    }

    @Override
    public void onCloseWindow(WebView window) {
        Log.d(TAG, "onCloseWindow requested");
        try {
            mActivity.closeTabForWebView(window);
        } catch (Exception e) {
            Log.e(TAG, "Error closing window popup", e);
        }
    }

    @Override
    public void onProgressChanged(WebView view, int newProgress) {
        super.onProgressChanged(view, newProgress);
        if (mProgressBar != null) {
            if (newProgress < 100) {
                mProgressBar.setVisibility(View.VISIBLE);
                mProgressBar.setProgress(newProgress);
            } else {
                mProgressBar.setVisibility(View.GONE);
            }
        }
    }

    @Override
    public void onReceivedTitle(WebView view, String title) {
        super.onReceivedTitle(view, title);
        if (title != null && !title.isEmpty()) {
            mActivity.updatePageTitle(title);
        }
    }

    /**
     * Chrome-style origin permission prompt for camera and microphone
     */
    @Override
    public void onPermissionRequest(final PermissionRequest request) {
        Log.i(TAG, "onPermissionRequest origin=" + request.getOrigin() + " resources=" + java.util.Arrays.toString(request.getResources()));

        final String origin = request.getOrigin().toString();
        final String[] resources = request.getResources();

        // Build list of human-readable permissions requested
        StringBuilder permList = new StringBuilder();
        for (String res : resources) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)) {
                permList.append("\n• Use your camera");
            } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)) {
                permList.append("\n• Use your microphone");
            } else {
                permList.append("\n• ").append(res);
            }
        }

        mActivity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                // Ensure native device permissions are requested first
                mActivity.ensureMediaPermissions();

                new AlertDialog.Builder(mActivity)
                        .setIcon(R.drawable.ic_lock)
                        .setTitle(origin + " wants to:")
                        .setMessage(permList.toString().trim())
                        .setPositiveButton("Allow", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                try {
                                    request.grant(resources);
                                    Log.i(TAG, "Granted permissions to " + origin);
                                } catch (Exception e) {
                                    Log.e(TAG, "Error granting permissions", e);
                                }
                            }
                        })
                        .setNegativeButton("Block", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                try {
                                    request.deny();
                                    Log.i(TAG, "Denied permissions to " + origin);
                                } catch (Exception e) {
                                    Log.e(TAG, "Error denying permissions", e);
                                }
                            }
                        })
                        .setCancelable(false)
                        .show();
            }
        });
    }

    @Override
    public boolean onJsAlert(WebView view, String url, String message, final JsResult result) {
        new AlertDialog.Builder(mActivity)
                .setTitle("Alert")
                .setMessage(message)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        result.confirm();
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface dialog) {
                        result.cancel();
                    }
                })
                .show();
        return true;
    }

    @Override
    public boolean onJsConfirm(WebView view, String url, String message, final JsResult result) {
        new AlertDialog.Builder(mActivity)
                .setTitle("Confirm")
                .setMessage(message)
                .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        result.confirm();
                    }
                })
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        result.cancel();
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface dialog) {
                        result.cancel();
                    }
                })
                .show();
        return true;
    }

    @Override
    public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
        Log.d("WebConsole", String.format("[%s:%d] %s",
                consoleMessage.sourceId(),
                consoleMessage.lineNumber(),
                consoleMessage.message()));
        return super.onConsoleMessage(consoleMessage);
    }
}
