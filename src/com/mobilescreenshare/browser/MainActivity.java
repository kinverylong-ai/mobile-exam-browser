package com.mobilescreenshare.browser;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final String TAG = "MainActivity";
    private static final int REQUEST_SCREEN_CAPTURE = 1001;
    private static final int REQUEST_PERMISSIONS = 1002;
    private static final String PREF_NAME = "GBrowserPrefs";
    private static final String KEY_DARK_MODE = "dark_mode_enabled";
    private static final String KEY_DESKTOP_MODE = "desktop_mode_enabled";
    private static final String KEY_BG_PLAY = "bg_play_enabled";

    private View mRootContainer;
    private LinearLayout mTopBar;
    private LinearLayout mBottomBar;
    private LinearLayout mOmniboxContainer;

    private FrameLayout mWebViewContainer;
    private EditText mUrlInput;
    private ImageView mSslLockIcon;
    private ImageView mBtnClearUrl;
    private ImageView mBtnNavGo;
    private TextView mBtnTabCount;
    private ImageView mBtnOverflowMenu;
    private ProgressBar mProgressBar;
    private LinearLayout mBannerScreenShare;
    private Button mBtnStopShareBanner;

    private ImageView mBtnNavBack;
    private ImageView mBtnNavForward;
    private ImageView mBtnNavCliKeys;
    private ImageView mBtnNavHome;
    private ImageView mBtnNavShare;
    private ImageView mBtnNavReload;
    private TermuxKeyboardManager mTermuxKeyboardManager;

    private ValueCallback<Uri[]> mFilePathCallback;
    private ValueCallback<Uri> mUploadMsgLegacy;
    private static final int REQUEST_FILE_CHOOSER = 2001;

    private MediaProjectionManager mProjectionManager;

    // Multi-Tab & Incognito Architecture
    private final List<BrowserTab> mTabs = new ArrayList<>();
    private int mCurrentTabIndex = -1;
    private int mNextTabId = 1;

    private boolean mDarkModeEnabled = true;
    private boolean mDesktopSiteEnabled = false;
    private boolean mBackgroundPlayEnabled = true;

    private String mLastCommittedUrl = "";
    public static final String CHROME_MOBILE_UA = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36";
    public static final String CHROME_DESKTOP_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mProjectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        loadPreferences();

        initViews();
        applyThemeToUi(mDarkModeEnabled);
        ensureMediaPermissions();
        setupScreenCaptureListener();

        // Ensure global cookies are enabled and flushed
        CookieManager.getInstance().setAcceptCookie(true);
        flushCookies();

        // Restore previously saved open tabs from disk
        boolean restored = restoreSavedTabs();
        if (!restored || mTabs.isEmpty()) {
            createNewTab("https://www.google.com", false);
        }

        // Handle external VIEW intent if launched with URL
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            String url = intent.getData().toString();
            if (url != null && !url.trim().isEmpty()) {
                createNewTab(url, false);
            }
        }
    }

    private void loadPreferences() {
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        mDarkModeEnabled = prefs.getBoolean(KEY_DARK_MODE, true);
        mDesktopSiteEnabled = prefs.getBoolean(KEY_DESKTOP_MODE, false);
        mBackgroundPlayEnabled = prefs.getBoolean(KEY_BG_PLAY, true);
    }

    private void savePreferences() {
        SharedPreferences.Editor editor = getSharedPreferences(PREF_NAME, MODE_PRIVATE).edit();
        editor.putBoolean(KEY_DARK_MODE, mDarkModeEnabled);
        editor.putBoolean(KEY_DESKTOP_MODE, mDesktopSiteEnabled);
        editor.putBoolean(KEY_BG_PLAY, mBackgroundPlayEnabled);
        editor.apply();
    }

    public boolean isDarkModeEnabled() {
        return mDarkModeEnabled;
    }

    public boolean isDesktopSiteEnabled() {
        return mDesktopSiteEnabled;
    }

    public boolean isBackgroundPlayEnabled() {
        return mBackgroundPlayEnabled;
    }

    public BrowserMode getCurrentMode() {
        return BrowserMode.PRACTICE;
    }

    public BrowserTab getActiveTab() {
        if (mCurrentTabIndex >= 0 && mCurrentTabIndex < mTabs.size()) {
            return mTabs.get(mCurrentTabIndex);
        }
        return null;
    }

    public WebView getActiveWebView() {
        BrowserTab tab = getActiveTab();
        return tab != null ? tab.getWebView() : null;
    }

    private void initViews() {
        mRootContainer = findViewById(R.id.rootContainer);
        mTopBar = findViewById(R.id.topBar);
        mBottomBar = findViewById(R.id.bottomBar);
        mOmniboxContainer = findViewById(R.id.omniboxContainer);
        mWebViewContainer = findViewById(R.id.webViewContainer);
        mUrlInput = findViewById(R.id.urlInput);
        mSslLockIcon = findViewById(R.id.sslLockIcon);
        mBtnClearUrl = findViewById(R.id.btnClearUrl);
        mBtnNavGo = findViewById(R.id.btnNavGo);
        mBtnTabCount = findViewById(R.id.btnTabCount);
        mBtnOverflowMenu = findViewById(R.id.btnOverflowMenu);
        mProgressBar = findViewById(R.id.progressBar);
        mBannerScreenShare = findViewById(R.id.bannerScreenShare);
        mBtnStopShareBanner = findViewById(R.id.btnStopShareBanner);

        mBtnNavBack = findViewById(R.id.btnNavBack);
        mBtnNavForward = findViewById(R.id.btnNavForward);
        mBtnNavCliKeys = findViewById(R.id.btnNavCliKeys);
        mBtnNavHome = findViewById(R.id.btnNavHome);
        mBtnNavShare = findViewById(R.id.btnNavShare);
        mBtnNavReload = findViewById(R.id.btnNavReload);

        View termuxBar = findViewById(R.id.termuxBarContainer);
        mTermuxKeyboardManager = new TermuxKeyboardManager(this, termuxBar);

        // SSL Lock click shows Chrome-style connection security info
        mSslLockIcon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSecuritySheet();
            }
        });

        // Go button click initiates navigation
        mBtnNavGo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                navigateFromInput();
            }
        });

        // Clear URL button and Go button visibility
        mUrlInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                boolean show = mUrlInput.hasFocus() && s.length() > 0;
                mBtnClearUrl.setVisibility(show ? View.VISIBLE : View.GONE);
                mBtnNavGo.setVisibility(show ? View.VISIBLE : View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        mUrlInput.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    WebView webView = getActiveWebView();
                    String currentUrl = (webView != null) ? webView.getUrl() : null;
                    if (currentUrl != null && !currentUrl.isEmpty()) {
                        mUrlInput.setText(currentUrl);
                    }
                    mUrlInput.selectAll();
                    boolean hasText = mUrlInput.getText().length() > 0;
                    mBtnClearUrl.setVisibility(hasText ? View.VISIBLE : View.GONE);
                    mBtnNavGo.setVisibility(hasText ? View.VISIBLE : View.GONE);
                } else {
                    mBtnClearUrl.setVisibility(View.GONE);
                    mBtnNavGo.setVisibility(View.GONE);
                    hideKeyboard();
                    // Slight delay so any pending button clicks (e.g. Go button) have consumed the text
                    mUrlInput.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            if (!mUrlInput.hasFocus()) {
                                WebView webView = getActiveWebView();
                                updateOmniboxDisplay((webView != null) ? webView.getUrl() : null);
                            }
                        }
                    }, 200);
                }
            }
        });

        mBtnClearUrl.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mUrlInput.setText("");
            }
        });

        mUrlInput.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO ||
                    actionId == EditorInfo.IME_ACTION_SEARCH ||
                    actionId == EditorInfo.IME_ACTION_DONE ||
                    actionId == EditorInfo.IME_ACTION_SEND ||
                    actionId == EditorInfo.IME_ACTION_UNSPECIFIED ||
                    (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    navigateFromInput();
                    return true;
                }
                return false;
            }
        });

        // Tab count button opens Tab Switcher Modal
        mBtnTabCount.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                showTabSwitcher();
            }
        });

        // Chrome 3-dots overflow menu
        mBtnOverflowMenu.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                showChromeMenu();
            }
        });

        // Stop share banner button
        mBtnStopShareBanner.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopScreenShare();
            }
        });

        // Bottom Navigation Bar buttons
        mBtnNavBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                WebView webView = getActiveWebView();
                if (webView != null) {
                    if (webView.canGoBack()) {
                        webView.goBack();
                    } else {
                        // Fallback for Single Page Apps
                        webView.evaluateJavascript("if (window.history && window.history.length > 1) { window.history.back(); }", null);
                    }
                }
            }
        });

        mBtnNavBack.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showHistoryDialog();
                return true;
            }
        });

        mBtnNavForward.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                WebView webView = getActiveWebView();
                if (webView != null) {
                    if (webView.canGoForward()) {
                        webView.goForward();
                    } else {
                        // Fallback for Single Page Apps
                        webView.evaluateJavascript("if (window.history) { window.history.forward(); }", null);
                    }
                }
            }
        });

        mBtnNavForward.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showHistoryDialog();
                return true;
            }
        });

        if (mBtnNavCliKeys != null) {
            mBtnNavCliKeys.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (mTermuxKeyboardManager != null) {
                        mTermuxKeyboardManager.toggleBarVisibility();
                        updateNavButtonStates();
                        Toast.makeText(MainActivity.this,
                                mTermuxKeyboardManager.isBarVisible() ? "Termux / CLI Keys Visible" : "Termux / CLI Keys Hidden",
                                Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        mBtnNavHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                WebView webView = getActiveWebView();
                if (webView != null) webView.loadUrl("https://screenshare.internal/test");
            }
        });

        mBtnNavShare.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                WebView webView = getActiveWebView();
                String currentUrl = (webView != null) ? webView.getUrl() : null;
                String origin = (currentUrl != null && !currentUrl.isEmpty()) ? currentUrl : "Candidate Screen Broadcast";
                showScreenSharePrompt(origin);
            }
        });

        mBtnNavReload.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideKeyboard();
                WebView webView = getActiveWebView();
                if (webView != null) webView.reload();
            }
        });

        updateNavButtonStates();
    }

    public void updateNavButtonStates() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                WebView activeWebView = getActiveWebView();
                if (mBtnNavBack != null && activeWebView != null) {
                    mBtnNavBack.setAlpha(activeWebView.canGoBack() ? 1.0f : 0.45f);
                }
                if (mBtnNavForward != null && activeWebView != null) {
                    mBtnNavForward.setAlpha(activeWebView.canGoForward() ? 1.0f : 0.45f);
                }
                if (mBtnNavCliKeys != null && mTermuxKeyboardManager != null) {
                    mBtnNavCliKeys.setAlpha(mTermuxKeyboardManager.isBarVisible() ? 1.0f : 0.45f);
                }
            }
        });
    }

    // ==========================================
    // Multi-Tab & Incognito Management System
    // ==========================================

    public void flushCookies() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                CookieManager.getInstance().flush();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error flushing cookies", e);
        }
    }

    public void saveTabsState() {
        TabPersistenceManager.saveTabs(this, mTabs, mCurrentTabIndex);
    }

    private boolean restoreSavedTabs() {
        TabPersistenceManager.SavedStateResult result = TabPersistenceManager.loadSavedTabs(this);
        if (result == null || result.tabs == null || result.tabs.isEmpty()) {
            return false;
        }
        for (TabPersistenceManager.SavedTabInfo info : result.tabs) {
            WebView webView = new WebView(this);
            setupWebViewForTab(webView, false);

            CustomWebChromeClient chromeClient = new CustomWebChromeClient(this, mProgressBar, false);
            CustomWebViewClient webViewClient = new CustomWebViewClient(this, false);
            webView.setWebChromeClient(chromeClient);
            webView.setWebViewClient(webViewClient);

            BrowserTab tab = new BrowserTab(info.id, info.url, false, webView, webViewClient, chromeClient);
            tab.setTitle(info.title);
            mTabs.add(tab);

            if (info.id >= mNextTabId) {
                mNextTabId = info.id + 1;
            }

            boolean stateRestored = false;
            if (info.hasStateFile) {
                stateRestored = TabPersistenceManager.restoreTabState(this, info.id, webView);
            }
            if (!stateRestored) {
                webView.loadUrl(info.url);
            }
        }

        int targetIndex = Math.min(Math.max(result.activeIndex, 0), mTabs.size() - 1);
        switchToTab(targetIndex);
        return true;
    }

    public void createNewTab(String url, boolean isIncognito) {
        WebView webView = new WebView(this);
        setupWebViewForTab(webView, isIncognito);

        CustomWebChromeClient chromeClient = new CustomWebChromeClient(this, mProgressBar, isIncognito);
        CustomWebViewClient webViewClient = new CustomWebViewClient(this, isIncognito);
        webView.setWebChromeClient(chromeClient);
        webView.setWebViewClient(webViewClient);

        BrowserTab tab = new BrowserTab(mNextTabId++, url, isIncognito, webView, webViewClient, chromeClient);
        mTabs.add(tab);

        switchToTab(mTabs.size() - 1);
        webView.loadUrl(url);

        if (isIncognito) {
            Toast.makeText(this, "Opened New Incognito Tab", Toast.LENGTH_SHORT).show();
        } else {
            saveTabsState();
            flushCookies();
        }
    }

    public WebView createWebViewForNewWindow(boolean isIncognito) {
        WebView webView = new WebView(this);
        setupWebViewForTab(webView, isIncognito);

        CustomWebChromeClient chromeClient = new CustomWebChromeClient(this, mProgressBar, isIncognito);
        CustomWebViewClient webViewClient = new CustomWebViewClient(this, isIncognito);
        webView.setWebChromeClient(chromeClient);
        webView.setWebViewClient(webViewClient);

        BrowserTab tab = new BrowserTab(mNextTabId++, "about:blank", isIncognito, webView, webViewClient, chromeClient);
        mTabs.add(tab);
        switchToTab(mTabs.size() - 1);
        if (!isIncognito) {
            saveTabsState();
            flushCookies();
        }
        return webView;
    }

    public void closeTabForWebView(WebView webView) {
        if (webView == null) return;
        for (int i = 0; i < mTabs.size(); i++) {
            if (mTabs.get(i).getWebView() == webView) {
                closeTab(i);
                break;
            }
        }
    }

    public void switchToTab(int index) {
        if (index < 0 || index >= mTabs.size()) return;

        mCurrentTabIndex = index;
        BrowserTab activeTab = mTabs.get(index);
        WebView activeWebView = activeTab.getWebView();

        mWebViewContainer.removeAllViews();
        mWebViewContainer.addView(activeWebView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        updateTabBadge();
        updateOmniboxDisplay(activeWebView.getUrl());
        updateNavButtonStates();

        if (mDarkModeEnabled) {
            activeTab.getWebViewClient().applyDarkModeCss(activeWebView);
        } else {
            activeTab.getWebViewClient().removeDarkModeCss(activeWebView);
        }

        saveTabsState();
    }

    public void closeTab(int index) {
        if (index < 0 || index >= mTabs.size()) return;

        BrowserTab tabToClose = mTabs.remove(index);
        if (!tabToClose.isIncognito()) {
            TabPersistenceManager.deleteTabStateFile(this, tabToClose.getId());
        }
        tabToClose.destroy();

        if (mTabs.isEmpty()) {
            createNewTab("https://www.google.com", false);
        } else {
            int newIndex = Math.min(index, mTabs.size() - 1);
            switchToTab(newIndex);
        }
        updateTabBadge();
        saveTabsState();
        flushCookies();
    }

    public void closeAllTabs() {
        for (BrowserTab tab : mTabs) {
            if (!tab.isIncognito()) {
                TabPersistenceManager.deleteTabStateFile(this, tab.getId());
            }
            tab.destroy();
        }
        mTabs.clear();
        TabPersistenceManager.clearAllSavedTabs(this);
        createNewTab("https://www.google.com", false);
        saveTabsState();
        flushCookies();
    }

    private void updateTabBadge() {
        if (mBtnTabCount == null) return;
        mBtnTabCount.setText(String.valueOf(mTabs.size()));
        BrowserTab activeTab = getActiveTab();
        int activeColor = mDarkModeEnabled ? Color.parseColor("#F7F8F8") : Color.parseColor("#202124");
        int incognitoColor = mDarkModeEnabled ? Color.parseColor("#828FFF") : Color.parseColor("#1A73E8");

        if (activeTab != null && activeTab.isIncognito()) {
            mBtnTabCount.setTextColor(incognitoColor);
        } else {
            mBtnTabCount.setTextColor(activeColor);
        }
    }

    public void showTabSwitcher() {
        final List<String> tabLabels = new ArrayList<>();
        for (int i = 0; i < mTabs.size(); i++) {
            BrowserTab tab = mTabs.get(i);
            String prefix = (i == mCurrentTabIndex) ? "[Active] " : "         ";
            String incognito = tab.isIncognito() ? "[Incognito] " : "";
            tabLabels.add(prefix + incognito + tab.getTitle() + "\n         " + tab.getUrl());
        }

        final CharSequence[] items = tabLabels.toArray(new CharSequence[0]);

        createThemedDialogBuilder()
                .setTitle("Open Tabs (" + mTabs.size() + ")")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switchToTab(which);
                    }
                })
                .setPositiveButton("New Tab", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        createNewTab("https://www.google.com", false);
                    }
                })
                .setNeutralButton("Incognito Tab", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        createNewTab("https://www.google.com", true);
                    }
                })
                .setNegativeButton("Close Tab", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        closeTab(mCurrentTabIndex);
                    }
                })
                .show();
    }

    private void setupWebViewForTab(WebView webView, boolean isIncognito) {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(true);
        settings.setGeolocationEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setTextZoom(100);

        // Hardware acceleration layer for 60/120Hz Monaco code editor & WebGL terminal rendering
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }

        // Enable cookies and third-party cookies across all tabs (crucial for Clerk, Google OAuth, Litmus, HackerRank)
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cookieManager.setAcceptThirdPartyCookies(webView, true);
        }

        if (isIncognito) {
            settings.setSaveFormData(false);
        } else {
            settings.setSaveFormData(true);
        }

        applyUserAgentTo(settings);
        applyDarkModeTo(settings);
        if (mDarkModeEnabled) {
            webView.setBackgroundColor(Color.parseColor("#121212"));
        } else {
            webView.setBackgroundColor(Color.WHITE);
        }

        WebView.setWebContentsDebuggingEnabled(false);
        webView.addJavascriptInterface(new ScreenShareBridge(this), "AndroidScreenShareBridge");

        // Touch on WebView dismisses the software keyboard
        webView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    if (mUrlInput.hasFocus()) {
                        mUrlInput.clearFocus();
                        hideKeyboard();
                    }
                }
                return false;
            }
        });

        // Download Manager integration
        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                try {
                    DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                    request.setMimeType(mimeType);
                    String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
                    request.setTitle(fileName);
                    request.setDescription("Downloading file via GBrowser...");
                    request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
                    DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    if (dm != null) {
                        dm.enqueue(request);
                        Toast.makeText(MainActivity.this, "Downloading: " + fileName, Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Download error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showChromeMenu() {
        String darkItem = mDarkModeEnabled ? "Light Mode" : "Dark Mode";
        String desktopItem = mDesktopSiteEnabled ? "Desktop Site: On" : "Desktop Site: Off";
        String bgPlayItem = mBackgroundPlayEnabled ? "Background Play: On" : "Background Play: Off";
        String shareItem = ScreenCaptureService.isCapturing() ? "Stop Screen Share" : "Share Screen";
        String cliKeysItem = (mTermuxKeyboardManager != null && mTermuxKeyboardManager.isBarVisible())
                ? "CLI / Termux Keys: On"
                : "CLI / Termux Keys: Off";

        final CharSequence[] items = {
                "New Tab",
                "New Incognito Tab",
                "Switch Tabs (" + mTabs.size() + ")",
                "Browsing History",
                cliKeysItem,
                bgPlayItem,
                darkItem,
                "Developer Console",
                shareItem,
                desktopItem,
                "Sign in to Google (gurination1@gmail.com)",
                "Connection Security",
                "Interview Diagnostics",
                "Reload Page",
                "Clear Browsing Data",
                "About GBrowser"
        };

        createThemedDialogBuilder()
                .setTitle("GBrowser Menu")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switch (which) {
                            case 0: // New Tab
                                createNewTab("https://www.google.com", false);
                                break;
                            case 1: // New Incognito Tab
                                createNewTab("https://www.google.com", true);
                                break;
                            case 2: // Switch Tabs
                                showTabSwitcher();
                                break;
                            case 3: // Browsing History
                                showHistoryDialog();
                                break;
                            case 4: // CLI / Termux Keys
                                if (mTermuxKeyboardManager != null) {
                                    mTermuxKeyboardManager.toggleBarVisibility();
                                    updateNavButtonStates();
                                    Toast.makeText(MainActivity.this,
                                            mTermuxKeyboardManager.isBarVisible() ? "Termux / CLI Keys Enabled" : "Termux / CLI Keys Disabled",
                                            Toast.LENGTH_SHORT).show();
                                }
                                break;
                            case 5: // Background Play (Samsung Browser Style)
                                mBackgroundPlayEnabled = !mBackgroundPlayEnabled;
                                savePreferences();
                                for (BrowserTab t : mTabs) {
                                    t.getWebViewClient().injectBackgroundPlay(t.getWebView());
                                }
                                Toast.makeText(MainActivity.this, mBackgroundPlayEnabled ? "Background Play Enabled (Plays in background)" : "Background Play Disabled", Toast.LENGTH_SHORT).show();
                                break;
                            case 6: // Dark Mode
                                mDarkModeEnabled = !mDarkModeEnabled;
                                savePreferences();
                                applyDarkMode(mDarkModeEnabled);
                                Toast.makeText(MainActivity.this, mDarkModeEnabled ? "Dark Mode Enabled" : "Light Mode Enabled", Toast.LENGTH_SHORT).show();
                                break;
                            case 7: // Developer Console
                                toggleDevTools();
                                break;
                            case 8: // Screen Share
                                if (ScreenCaptureService.isCapturing()) {
                                    stopScreenShare();
                                } else {
                                    WebView webView = getActiveWebView();
                                    String currentUrl = (webView != null) ? webView.getUrl() : null;
                                    showScreenSharePrompt(currentUrl != null ? currentUrl : "Candidate Broadcast");
                                }
                                break;
                            case 9: // Desktop Site
                                mDesktopSiteEnabled = !mDesktopSiteEnabled;
                                savePreferences();
                                for (BrowserTab t : mTabs) {
                                    applyUserAgentTo(t.getWebView().getSettings());
                                }
                                WebView webView = getActiveWebView();
                                if (webView != null) webView.reload();
                                Toast.makeText(MainActivity.this, mDesktopSiteEnabled ? "Desktop Site Enabled" : "Mobile Site Enabled", Toast.LENGTH_SHORT).show();
                                break;
                            case 10: // Sign in to Google
                                createNewTab("https://accounts.google.com/ServiceLogin?Email=gurination1@gmail.com", false);
                                Toast.makeText(MainActivity.this, "Opening Google Sign-In...", Toast.LENGTH_SHORT).show();
                                break;
                            case 11: // Connection Security
                                showSecuritySheet();
                                break;
                            case 12: // Test Suite
                                createNewTab("https://screenshare.internal/test", false);
                                break;
                            case 13: // Reload
                                WebView wv = getActiveWebView();
                                if (wv != null) wv.reload();
                                break;
                            case 14: // Clear Browsing Data
                                showClearBrowsingDataDialog();
                                break;
                            case 15: // About
                                showAboutDialog();
                                break;
                        }
                    }
                })
                .show();
    }

    private void showHistoryDialog() {
        final List<HistoryItem> items = HistoryManager.getInstance(this).getAllEntries(200);
        if (items.isEmpty()) {
            createThemedDialogBuilder()
                    .setTitle("Browsing History")
                    .setMessage("No browsing history found.\nVisited pages will appear here automatically.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        List<String> displayList = new ArrayList<>();
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("MMM d, h:mm a", java.util.Locale.getDefault());

        for (HistoryItem item : items) {
            String timeStr = sdf.format(new java.util.Date(item.getTimestamp()));
            displayList.add(item.getTitle() + "\n" + item.getUrl() + "  (" + timeStr + ")");
        }

        final CharSequence[] charItems = displayList.toArray(new CharSequence[0]);

        createThemedDialogBuilder()
                .setTitle("Browsing History (" + items.size() + ")")
                .setItems(charItems, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, final int which) {
                        final HistoryItem selected = items.get(which);
                        final CharSequence[] options = {"Open in Active Tab", "Open in New Tab", "Delete Entry"};
                        createThemedDialogBuilder()
                                .setTitle(selected.getTitle())
                                .setItems(options, new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int opt) {
                                        if (opt == 0) {
                                            WebView activeWv = getActiveWebView();
                                            if (activeWv != null) {
                                                activeWv.loadUrl(selected.getUrl());
                                            }
                                        } else if (opt == 1) {
                                            createNewTab(selected.getUrl(), false);
                                        } else if (opt == 2) {
                                            HistoryManager.getInstance(MainActivity.this).deleteEntry(selected.getId());
                                            Toast.makeText(MainActivity.this, "History entry deleted", Toast.LENGTH_SHORT).show();
                                        }
                                    }
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                })
                .setPositiveButton("Clear All History", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        createThemedDialogBuilder()
                                .setTitle("Clear All History")
                                .setMessage("Are you sure you want to delete all browsing history?")
                                .setPositiveButton("Clear", new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface d, int w) {
                                        HistoryManager.getInstance(MainActivity.this).clearHistory();
                                        Toast.makeText(MainActivity.this, "Browsing history cleared", Toast.LENGTH_SHORT).show();
                                    }
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showClearBrowsingDataDialog() {
        createThemedDialogBuilder()
                .setTitle("Clear Browsing Data")
                .setMessage("This will clear:\n• Browsing History\n• Cached images and files\n• Cookies and site data (logins)")
                .setPositiveButton("Clear Data", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        HistoryManager.getInstance(MainActivity.this).clearHistory();
                        for (BrowserTab t : mTabs) {
                            t.getWebView().clearCache(true);
                        }
                        CookieManager.getInstance().removeAllCookies(null);
                        flushCookies();
                        try {
                            WebStorage.getInstance().deleteAllData();
                        } catch (Exception ignored) {}
                        Toast.makeText(MainActivity.this, "Browsing history, cookies, and cache cleared", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSecuritySheet() {
        WebView webView = getActiveWebView();
        String url = (webView != null) ? webView.getUrl() : null;
        boolean isHttps = url != null && url.startsWith("https://");
        BrowserTab activeTab = getActiveTab();
        boolean isIncognito = activeTab != null && activeTab.isIncognito();
        String host = (url != null) ? Uri.parse(url).getHost() : "local";

        int iconRes = isIncognito ? R.drawable.ic_incognito : (isHttps ? R.drawable.ic_lock : R.drawable.ic_shield_warning);
        String title = isIncognito ? "Incognito & Private Connection" : (isHttps ? "Connection is secure" : "Connection is not secure");
        String message = isHttps ?
                "Your information (for example, passwords, interview answers, or camera streams) is private when it is sent to this site (" + host + ").\n\n• Certificate: Valid (256-bit TLS Encryption)\n• Mode: " + (isIncognito ? "Incognito (No history/cookies saved)" : "Standard") + "\n• Background Audio: " + (mBackgroundPlayEnabled ? "Active" : "Disabled") + "\n• Identity: GBrowser 1.0 Mobile" :
                "You should not enter any sensitive information (for example, passwords or credit cards) on this site (" + host + "), because it could be seen by attackers.";

        createThemedDialogBuilder()
                .setIcon(iconRes)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Close", null)
                .show();
    }

    private void showAboutDialog() {
        createThemedDialogBuilder()
                .setIcon(R.drawable.ic_launcher)
                .setTitle("GBrowser 1.0")
                .setMessage("A modern mobile browser built for interview candidates, students, and power users.\n\n• Background Play (YouTube/audio continues playing when exiting app)\n• Multi-Tab navigation & Incognito Mode\n• Screen Share (getDisplayMedia) over HTTPS\n• Built-in Developer Console (Eruda)\n• Chrome-grade SSL certificate security\n• Dark Mode engine\n• WebRTC Camera & Mic proctoring ready")
                .setPositiveButton("OK", null)
                .show();
    }

    public void applyDarkMode(boolean enabled) {
        applyThemeToUi(enabled);
        for (BrowserTab tab : mTabs) {
            WebView wv = tab.getWebView();
            applyDarkModeTo(wv.getSettings());
            if (enabled) {
                tab.getWebViewClient().applyDarkModeCss(wv);
            } else {
                tab.getWebViewClient().removeDarkModeCss(wv);
            }
        }
    }

    private void applyDarkModeTo(WebSettings settings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            settings.setForceDark(mDarkModeEnabled ? WebSettings.FORCE_DARK_ON : WebSettings.FORCE_DARK_OFF);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            settings.setAlgorithmicDarkeningAllowed(mDarkModeEnabled);
        }
    }

    private int dpToPx(float dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + 0.5f);
    }

    public void applyThemeToUi(boolean darkMode) {
        int bgColor = darkMode ? Color.parseColor("#010102") : Color.parseColor("#FFFFFF");
        int surfaceColor = darkMode ? Color.parseColor("#0F1011") : Color.parseColor("#FFFFFF");
        int omniboxBgColor = darkMode ? Color.parseColor("#141516") : Color.parseColor("#F1F3F4");
        int omniboxStrokeColor = darkMode ? Color.parseColor("#23252A") : Color.parseColor("#DADCE0");
        int textColor = darkMode ? Color.parseColor("#F7F8F8") : Color.parseColor("#202124");
        int hintColor = darkMode ? Color.parseColor("#8A8F98") : Color.parseColor("#5F6368");
        int iconColor = darkMode ? Color.parseColor("#F7F8F8") : Color.parseColor("#3C4043");
        int secondaryIconColor = darkMode ? Color.parseColor("#8A8F98") : Color.parseColor("#5F6368");
        int goBtnColor = darkMode ? Color.parseColor("#828FFF") : Color.parseColor("#1A73E8");

        // 1. Root container background
        if (mRootContainer != null) {
            mRootContainer.setBackgroundColor(bgColor);
        }

        // 2. Status & Navigation bar colors with icon contrast flags
        Window window = getWindow();
        if (window != null) {
            window.setStatusBarColor(surfaceColor);
            window.setNavigationBarColor(surfaceColor);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                View decor = window.getDecorView();
                int flags = decor.getSystemUiVisibility();
                if (!darkMode) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (!darkMode) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    } else {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                }
                decor.setSystemUiVisibility(flags);
            }
        }

        // 3. Top and Bottom bars
        if (mTopBar != null) {
            mTopBar.setBackgroundColor(surfaceColor);
        }
        if (mBottomBar != null) {
            mBottomBar.setBackgroundColor(surfaceColor);
        }

        // 4. Omnibox shape
        if (mOmniboxContainer != null) {
            GradientDrawable omniboxBg = new GradientDrawable();
            omniboxBg.setShape(GradientDrawable.RECTANGLE);
            omniboxBg.setCornerRadius(dpToPx(10));
            omniboxBg.setColor(omniboxBgColor);
            omniboxBg.setStroke(dpToPx(1), omniboxStrokeColor);
            mOmniboxContainer.setBackground(omniboxBg);
        }

        // 5. URL Input
        if (mUrlInput != null) {
            mUrlInput.setTextColor(textColor);
            mUrlInput.setHintTextColor(hintColor);
        }

        // 6. Navigation and Action Icons
        if (mBtnOverflowMenu != null) mBtnOverflowMenu.setColorFilter(iconColor);
        if (mBtnNavBack != null) mBtnNavBack.setColorFilter(iconColor);
        if (mBtnNavForward != null) mBtnNavForward.setColorFilter(iconColor);
        if (mBtnNavHome != null) mBtnNavHome.setColorFilter(iconColor);
        if (mBtnNavShare != null) mBtnNavShare.setColorFilter(iconColor);
        if (mBtnNavReload != null) mBtnNavReload.setColorFilter(iconColor);
        if (mBtnClearUrl != null) mBtnClearUrl.setColorFilter(secondaryIconColor);
        if (mBtnNavGo != null) mBtnNavGo.setColorFilter(goBtnColor);

        // 7. Tab Counter Badge
        if (mBtnTabCount != null) {
            GradientDrawable tabBadgeBg = new GradientDrawable();
            tabBadgeBg.setShape(GradientDrawable.RECTANGLE);
            tabBadgeBg.setCornerRadius(dpToPx(6));
            tabBadgeBg.setColor(omniboxBgColor);
            tabBadgeBg.setStroke(dpToPx(1.5f), secondaryIconColor);
            mBtnTabCount.setBackground(tabBadgeBg);
            updateTabBadge();
        }

        // 8. Progress Bar Tint
        if (mProgressBar != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            mProgressBar.setProgressTintList(ColorStateList.valueOf(goBtnColor));
        }

        // 9. Update SSL icon and Omnibox display
        WebView activeWebView = getActiveWebView();
        if (activeWebView != null) {
            updateOmniboxDisplay(activeWebView.getUrl());
        }
    }

    private AlertDialog.Builder createThemedDialogBuilder() {
        return new AlertDialog.Builder(this, mDarkModeEnabled ? AlertDialog.THEME_DEVICE_DEFAULT_DARK : AlertDialog.THEME_DEVICE_DEFAULT_LIGHT);
    }

    private void applyUserAgentTo(WebSettings settings) {
        if (mDesktopSiteEnabled) {
            settings.setUserAgentString(CHROME_DESKTOP_UA);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
            settings.setSupportZoom(true);
            settings.setBuiltInZoomControls(true);
            settings.setDisplayZoomControls(false);
            settings.setTextZoom(100);
        } else {
            settings.setUserAgentString(CHROME_MOBILE_UA);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
            settings.setSupportZoom(true);
            settings.setBuiltInZoomControls(true);
            settings.setDisplayZoomControls(false);
            settings.setTextZoom(100);
        }
    }

    public void hideKeyboard() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                View view = getCurrentFocus();
                if (view == null) {
                    view = mUrlInput;
                }
                if (view != null) {
                    InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
                    }
                    view.clearFocus();
                }
                WebView webView = getActiveWebView();
                if (webView != null) {
                    webView.requestFocus();
                }
            }
        });
    }

    private void toggleDevTools() {
        WebView webView = getActiveWebView();
        if (webView == null) return;

        BrowserTab activeTab = getActiveTab();
        final String erudaSource = (activeTab != null && activeTab.getWebViewClient() != null)
                ? activeTab.getWebViewClient().getErudaScript() : null;

        String safeSource = erudaSource != null ? JSONObject.quote(erudaSource) : "\"\"";

        String script =
                "(function() {" +
                "  function toggle() {" +
                "    if (!window.__erudaInitialized) {" +
                "      window.eruda.init({ defaults: { displaySize: 60, transparency: 0.95 } });" +
                "      window.__erudaInitialized = true;" +
                "    }" +
                "    var el = document.getElementById('eruda');" +
                "    if (el && el.style.display !== 'none') {" +
                "      window.eruda.hide();" +
                "    } else {" +
                "      window.eruda.show();" +
                "    }" +
                "  }" +
                "  if (window.eruda) {" +
                "    toggle();" +
                "  } else {" +
                "    try {" +
                "      var s = document.createElement('script');" +
                "      s.type = 'text/javascript';" +
                "      s.textContent = " + safeSource + ";" +
                "      document.documentElement.appendChild(s);" +
                "      toggle();" +
                "    } catch(e) {" +
                "      console.error('Eruda injection failed', e);" +
                "    }" +
                "  }" +
                "})();";
        webView.evaluateJavascript(script, null);
    }

    private void navigateFromInput() {
        hideKeyboard();
        String rawInput = mUrlInput.getText().toString();
        if (rawInput == null) return;

        // Clean quotes, invisible unicode characters, and whitespace from clipboard paste
        String input = rawInput.replaceAll("[\"']", "")
                               .replaceAll("[\\u200B\\u200C\\u200D\\uFEFF]", "")
                               .trim();
        if (input.isEmpty()) return;

        WebView webView = getActiveWebView();
        if (webView == null) return;

        if (input.equalsIgnoreCase("test") || input.equalsIgnoreCase("about:test")) {
            input = "https://screenshare.internal/test";
        } else if (!input.startsWith("http://") && !input.startsWith("https://") && !input.startsWith("file://") && !input.startsWith("about:")) {
            if (input.contains(".") && !input.contains(" ")) {
                input = "https://" + input;
            } else {
                input = "https://www.google.com/search?q=" + Uri.encode(input);
            }
        }

        mLastCommittedUrl = input;
        webView.loadUrl(input);
        mUrlInput.clearFocus();
    }

    public void onPageNavigationStarted(WebView view, String url) {
        if (view == getActiveWebView()) {
            hideKeyboard();
            updateOmniboxDisplay(url);
        }
    }

    public void onPageNavigationFinished(WebView view, String url) {
        BrowserTab matchingTab = null;
        for (BrowserTab tab : mTabs) {
            if (tab.getWebView() == view) {
                matchingTab = tab;
                tab.setUrl(url);
                String title = view.getTitle();
                if (title != null && !title.isEmpty()) {
                    tab.setTitle(title);
                }
                break;
            }
        }

        if (matchingTab != null && !matchingTab.isIncognito()) {
            HistoryManager.getInstance(this).addEntry(matchingTab.getTitle(), url);
            flushCookies();
            saveTabsState();
        }

        if (view == getActiveWebView()) {
            updateOmniboxDisplay(url);
            BrowserTab activeTab = getActiveTab();
            if (activeTab != null) {
                if (mDarkModeEnabled) {
                    activeTab.getWebViewClient().applyDarkModeCss(view);
                } else {
                    activeTab.getWebViewClient().removeDarkModeCss(view);
                }
            }
            updateNavButtonStates();
        }
    }

    private void updateOmniboxDisplay(String url) {
        if (url == null) return;

        BrowserTab activeTab = getActiveTab();
        boolean isIncognito = (activeTab != null && activeTab.isIncognito());

        int incognitoColor = mDarkModeEnabled ? Color.parseColor("#828FFF") : Color.parseColor("#1A73E8");
        int safeColor = Color.parseColor("#27A644");
        int warningColor = Color.parseColor("#F2994A");
        int defaultColor = mDarkModeEnabled ? Color.parseColor("#828FFF") : Color.parseColor("#1A73E8");

        if (isIncognito) {
            mSslLockIcon.setImageResource(R.drawable.ic_incognito);
            mSslLockIcon.setColorFilter(incognitoColor);
        } else if (url.startsWith("https://")) {
            mSslLockIcon.setImageResource(R.drawable.ic_lock);
            mSslLockIcon.setColorFilter(safeColor);
        } else if (url.startsWith("http://")) {
            mSslLockIcon.setImageResource(R.drawable.ic_shield_warning);
            mSslLockIcon.setColorFilter(warningColor);
        } else {
            mSslLockIcon.setImageResource(R.drawable.ic_globe);
            mSslLockIcon.setColorFilter(defaultColor);
        }

        if (!mUrlInput.hasFocus()) {
            try {
                Uri uri = Uri.parse(url);
                String host = uri.getHost();
                if (host != null && !host.isEmpty()) {
                    mUrlInput.setText(host);
                } else {
                    mUrlInput.setText(url);
                }
            } catch (Exception e) {
                mUrlInput.setText(url);
            }
        }
    }

    public void updatePageTitle(String title) {
        BrowserTab activeTab = getActiveTab();
        if (activeTab != null && title != null && !title.isEmpty()) {
            activeTab.setTitle(title);
        }
    }

    public void showScreenSharePrompt(final String origin) {
        createThemedDialogBuilder()
                .setIcon(R.drawable.ic_screen_share)
                .setTitle("Screen Share Request")
                .setMessage("Website:\n" + origin + "\n\nThis platform requests your phone screen capture for the interview session.\n\nYour screen will be broadcast live. Allow screen sharing?")
                .setPositiveButton("Allow & Start", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        launchMediaProjectionConsent();
                    }
                })
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        notifyWebScreenShareResult(false, "Screen share permission cancelled by candidate");
                    }
                })
                .setCancelable(false)
                .show();
    }

    private void launchMediaProjectionConsent() {
        if (mProjectionManager != null) {
            Intent captureIntent = mProjectionManager.createScreenCaptureIntent();
            startActivityForResult(captureIntent, REQUEST_SCREEN_CAPTURE);
        } else {
            notifyWebScreenShareResult(false, "MediaProjection service not available on this device");
        }
    }

    public boolean openFileChooser(ValueCallback<Uri[]> filePathCallback, WebChromeClient.FileChooserParams fileChooserParams) {
        if (mFilePathCallback != null) {
            mFilePathCallback.onReceiveValue(null);
            mFilePathCallback = null;
        }
        mFilePathCallback = filePathCallback;

        Intent intent = null;
        if (fileChooserParams != null) {
            try {
                intent = fileChooserParams.createIntent();
            } catch (Exception e) {
                Log.e(TAG, "Error creating intent from fileChooserParams", e);
            }
        }
        if (intent == null) {
            intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
        }

        if (fileChooserParams != null && fileChooserParams.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        }

        Intent chooserIntent = Intent.createChooser(intent, "Choose File to Upload");
        try {
            startActivityForResult(chooserIntent, REQUEST_FILE_CHOOSER);
            return true;
        } catch (ActivityNotFoundException e) {
            Log.e(TAG, "Cannot start file chooser activity", e);
            if (mFilePathCallback != null) {
                mFilePathCallback.onReceiveValue(null);
                mFilePathCallback = null;
            }
            Toast.makeText(this, "No file browser available to choose file", Toast.LENGTH_SHORT).show();
            return false;
        }
    }

    public void openLegacyFileChooser(ValueCallback<Uri> uploadMsg, String acceptType) {
        if (mUploadMsgLegacy != null) {
            mUploadMsgLegacy.onReceiveValue(null);
            mUploadMsgLegacy = null;
        }
        mUploadMsgLegacy = uploadMsg;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType((acceptType != null && !acceptType.isEmpty()) ? acceptType : "*/*");
        try {
            startActivityForResult(Intent.createChooser(intent, "Choose File to Upload"), REQUEST_FILE_CHOOSER);
        } catch (Exception e) {
            Log.e(TAG, "Cannot start legacy file chooser", e);
            if (mUploadMsgLegacy != null) {
                mUploadMsgLegacy.onReceiveValue(null);
                mUploadMsgLegacy = null;
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_FILE_CHOOSER) {
            if (mFilePathCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && data != null) {
                    results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                    if (results == null) {
                        if (data.getClipData() != null) {
                            int count = data.getClipData().getItemCount();
                            results = new Uri[count];
                            for (int i = 0; i < count; i++) {
                                results[i] = data.getClipData().getItemAt(i).getUri();
                            }
                        } else if (data.getData() != null) {
                            results = new Uri[]{ data.getData() };
                        }
                    }
                }
                mFilePathCallback.onReceiveValue(results);
                mFilePathCallback = null;
            }
            if (mUploadMsgLegacy != null) {
                Uri result = (data == null || resultCode != RESULT_OK) ? null : data.getData();
                mUploadMsgLegacy.onReceiveValue(result);
                mUploadMsgLegacy = null;
            }
            return;
        }
        if (requestCode == REQUEST_SCREEN_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                startScreenCaptureService(resultCode, data);
                notifyWebScreenShareResult(true, null);
                mBannerScreenShare.setVisibility(View.VISIBLE);
                Toast.makeText(this, "Screen Share Live", Toast.LENGTH_SHORT).show();
            } else {
                notifyWebScreenShareResult(false, "System screen capture permission was not granted");
                mBannerScreenShare.setVisibility(View.GONE);
            }
        }
    }

    private void startScreenCaptureService(int resultCode, Intent data) {
        DisplayMetrics metrics = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(metrics);

        Intent intent = new Intent(this, ScreenCaptureService.class);
        intent.setAction(ScreenCaptureService.ACTION_START);
        intent.putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode);
        intent.putExtra(ScreenCaptureService.EXTRA_DATA, data);
        intent.putExtra(ScreenCaptureService.EXTRA_WIDTH, metrics.widthPixels);
        intent.putExtra(ScreenCaptureService.EXTRA_HEIGHT, metrics.heightPixels);
        intent.putExtra(ScreenCaptureService.EXTRA_DENSITY, metrics.densityDpi);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    public void stopScreenShare() {
        Intent intent = new Intent(this, ScreenCaptureService.class);
        intent.setAction(ScreenCaptureService.ACTION_STOP);
        startService(intent);

        mBannerScreenShare.setVisibility(View.GONE);
        for (BrowserTab tab : mTabs) {
            tab.getWebView().evaluateJavascript("if (window.__onNativeScreenShareStopped) { window.__onNativeScreenShareStopped(); }", null);
        }
        Toast.makeText(this, "Screen Share Stopped", Toast.LENGTH_SHORT).show();
    }

    private void setupScreenCaptureListener() {
        ScreenCaptureService.setFrameListener(new ScreenCaptureService.FrameListener() {
            @Override
            public void onFrameCaptured(byte[] jpegBytes) {
                // Served in-memory via shouldInterceptRequest
            }

            @Override
            public void onCaptureStopped() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        mBannerScreenShare.setVisibility(View.GONE);
                        for (BrowserTab tab : mTabs) {
                            tab.getWebView().evaluateJavascript("if (window.__onNativeScreenShareStopped) { window.__onNativeScreenShareStopped(); }", null);
                        }
                    }
                });
            }
        });
    }

    public void notifyWebScreenShareResult(final boolean success, final String errorMsg) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                String js;
                if (success) {
                    js = "if (window.__onScreenShareResult) { window.__onScreenShareResult(true, null); }";
                } else {
                    String sanitized = errorMsg != null ? errorMsg.replace("'", "\\'") : "Permission Denied";
                    js = "if (window.__onScreenShareResult) { window.__onScreenShareResult(false, '" + sanitized + "'); }";
                }
                WebView webView = getActiveWebView();
                if (webView != null) {
                    webView.evaluateJavascript(js, null);
                }
            }
        });
    }

    public String getDisplayMetricsJson() {
        try {
            DisplayMetrics metrics = new DisplayMetrics();
            getWindowManager().getDefaultDisplay().getRealMetrics(metrics);
            JSONObject obj = new JSONObject();
            obj.put("width", metrics.widthPixels);
            obj.put("height", metrics.heightPixels);
            obj.put("density", metrics.densityDpi);
            return obj.toString();
        } catch (Exception e) {
            return "{\"width\":720,\"height\":1280,\"density\":320}";
        }
    }

    public void ensureMediaPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            List<String> needed = new ArrayList<>();
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.CAMERA);
            }
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                needed.add(Manifest.permission.RECORD_AUDIO);
            }
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                needed.add("android.permission.POST_NOTIFICATIONS");
            }
            if (!needed.isEmpty()) {
                requestPermissions(needed.toArray(new String[0]), REQUEST_PERMISSIONS);
            }
        }
    }

    // ==========================================
    // Samsung Browser Style Background Play
    // ==========================================

    @Override
    public void onBackPressed() {
        if (mUrlInput.hasFocus()) {
            mUrlInput.clearFocus();
            hideKeyboard();
            WebView webView = getActiveWebView();
            updateOmniboxDisplay((webView != null) ? webView.getUrl() : null);
            return;
        }

        WebView webView = getActiveWebView();
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            // Like Samsung Browser: do not destroy activity / media playback, move task to background!
            moveTaskToBack(true);
        }
    }

    @Override
    public void onUserLeaveHint() {
        super.onUserLeaveHint();
        // Enter Picture-in-Picture mode on home button press if enabled
        if (mBackgroundPlayEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                enterPictureInPictureMode();
            } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        flushCookies();
        saveTabsState();
        // CRITICAL FOR SAMSUNG BROWSER BACKGROUND PLAY:
        // Do NOT call mWebView.onPause() or pauseTimers()!
        // This keeps YouTube, audio, podcasts, and video streaming actively in the background.
    }

    @Override
    protected void onStop() {
        super.onStop();
        flushCookies();
        saveTabsState();
        // Keep media sessions alive in background
    }

    @Override
    protected void onDestroy() {
        flushCookies();
        saveTabsState();
        if (isFinishing()) {
            stopScreenShare();
            for (BrowserTab tab : mTabs) {
                tab.destroy();
            }
            mTabs.clear();
        }
        super.onDestroy();
    }

    public void handleRenderProcessCrashed() {
        Log.w(TAG, "Render process crashed - recovering active tab gracefully");
        Toast.makeText(this, "Page memory exceeded. Reloading tab...", Toast.LENGTH_SHORT).show();
        int index = mCurrentTabIndex;
        if (index >= 0 && index < mTabs.size()) {
            BrowserTab oldTab = mTabs.get(index);
            String url = oldTab.getUrl();
            boolean isIncog = oldTab.isIncognito();
            mTabs.remove(index);

            WebView newWv = new WebView(this);
            setupWebViewForTab(newWv, isIncog);
            CustomWebChromeClient chromeClient = new CustomWebChromeClient(this, mProgressBar, isIncog);
            CustomWebViewClient webViewClient = new CustomWebViewClient(this, isIncog);
            newWv.setWebChromeClient(chromeClient);
            newWv.setWebViewClient(webViewClient);

            BrowserTab newTab = new BrowserTab(oldTab.getId(), url, isIncog, newWv, webViewClient, chromeClient);
            mTabs.add(index, newTab);
            switchToTab(index);
            if (url != null && !url.isEmpty() && !url.equals("about:blank")) {
                newWv.loadUrl(url);
            }
        }
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_MODERATE) {
            flushCookies();
            saveTabsState();
            for (int i = 0; i < mTabs.size(); i++) {
                if (i != mCurrentTabIndex) {
                    WebView wv = mTabs.get(i).getWebView();
                    if (wv != null) {
                        wv.clearCache(false);
                    }
                }
            }
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (mTermuxKeyboardManager != null && mTermuxKeyboardManager.isCtrlActive()) {
            WebView activeWv = getActiveWebView();
            if (activeWv != null && activeWv.hasFocus()) {
                int meta = event.getMetaState() | KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
                KeyEvent ctrlEvent = new KeyEvent(event.getDownTime(), event.getEventTime(), event.getAction(),
                        event.getKeyCode(), event.getRepeatCount(), meta);
                activeWv.dispatchKeyEvent(ctrlEvent);
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    mTermuxKeyboardManager.unlatchCtrl();
                }
                return true;
            }
        }

        WebView activeWv = getActiveWebView();
        if (activeWv != null && activeWv.hasFocus()) {
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.KEYCODE_TAB ||
                keyCode == KeyEvent.KEYCODE_ESCAPE ||
                keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                keyCode == KeyEvent.KEYCODE_DPAD_DOWN ||
                keyCode == KeyEvent.KEYCODE_DPAD_LEFT ||
                keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ||
                (event.isCtrlPressed() && (keyCode == KeyEvent.KEYCODE_S ||
                                           keyCode == KeyEvent.KEYCODE_P ||
                                           keyCode == KeyEvent.KEYCODE_F ||
                                           keyCode == KeyEvent.KEYCODE_Z ||
                                           keyCode == KeyEvent.KEYCODE_C ||
                                           keyCode == KeyEvent.KEYCODE_D ||
                                           keyCode == KeyEvent.KEYCODE_L ||
                                           keyCode == KeyEvent.KEYCODE_A ||
                                           keyCode == KeyEvent.KEYCODE_E ||
                                           keyCode == KeyEvent.KEYCODE_SLASH))) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    activeWv.dispatchKeyEvent(event);
                } else if (event.getAction() == KeyEvent.ACTION_UP) {
                    activeWv.dispatchKeyEvent(event);
                }
                return true;
            }
        }
        return super.dispatchKeyEvent(event);
    }
}
