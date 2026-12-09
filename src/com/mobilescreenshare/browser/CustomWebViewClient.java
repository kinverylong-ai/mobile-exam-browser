package com.mobilescreenshare.browser;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslError;
import android.util.Log;
import android.view.ViewGroup;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class CustomWebViewClient extends WebViewClient {
    private static final String TAG = "CustomWebViewClient";
    private final MainActivity mActivity;
    private final boolean mIsIncognito;
    private String mBridgeScript = null;
    private String mErudaScript = null;
    private String mDesktopScript = null;

    public static boolean isGoogleAuthUrl(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase();
        return lower.contains("accounts.google.")
                || lower.contains("myaccount.google.")
                || lower.contains("accounts.youtube.")
                || lower.contains("oauth2.googleapis.")
                || lower.contains("apis.google.com/oauth")
                || lower.contains("google.com/signin")
                || lower.contains("google.com/servicelogin")
                || lower.contains("google.com/accounts");
    }

    private static final String GOOGLE_AUTH_STEALTH_JS =
            "(function() {" +
            "  try { delete window.AndroidScreenShareBridge; } catch(e) {}" +
            "  try {" +
            "    Object.defineProperty(window, 'AndroidScreenShareBridge', {" +
            "      get: function() { return undefined; }," +
            "      set: function(v) {}," +
            "      configurable: true" +
            "    });" +
            "  } catch(e) {}" +
            "  try { delete window.__bgPlayInjected; delete window.__mobileScreenShareInitialized; } catch(e) {}" +
            "  try {" +
            "    Object.defineProperty(navigator, 'webdriver', {" +
            "      get: function() { return false; }," +
            "      configurable: true" +
            "    });" +
            "  } catch(e) {}" +
            "  try {" +
            "    if (!window.chrome) {" +
            "      window.chrome = {" +
            "        app: { isInstalled: false }," +
            "        runtime: {}" +
            "      };" +
            "    }" +
            "  } catch(e) {}" +
            "  try {" +
            "    if (!navigator.userAgentData) {" +
            "      var brandsList = [" +
            "        { brand: 'Chromium', version: '130' }," +
            "        { brand: 'Google Chrome', version: '130' }," +
            "        { brand: 'Not?A_Brand', version: '99' }" +
            "      ];" +
            "      Object.defineProperty(navigator, 'userAgentData', {" +
            "        get: function() {" +
            "          return {" +
            "            brands: brandsList," +
            "            mobile: true," +
            "            platform: 'Android'," +
            "            getHighEntropyValues: function(hints) {" +
            "              return Promise.resolve({" +
            "                brands: brandsList," +
            "                mobile: true," +
            "                platform: 'Android'," +
            "                platformVersion: '10.0.0'," +
            "                architecture: ''," +
            "                model: 'K'" +
            "              });" +
            "            }" +
            "          };" +
            "        }," +
            "        configurable: true" +
            "      });" +
            "    }" +
            "  } catch(e) {}" +
            "})();";

    private static final String BACKGROUND_PLAY_JS =
            "(function() {" +
            "  if (window.__bgPlayInjected) return;" +
            "  window.__bgPlayInjected = true;" +
            "  try {" +
            "    var target = (typeof Document !== 'undefined' && Document.prototype) ? Document.prototype : document;" +
            "    Object.defineProperty(target, 'hidden', { get: function() { return false; }, configurable: true });" +
            "    Object.defineProperty(target, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });" +
            "    const stopVis = function(e) { e.stopImmediatePropagation(); };" +
            "    window.addEventListener('visibilitychange', stopVis, true);" +
            "    document.addEventListener('visibilitychange', stopVis, true);" +
            "  } catch(e) {}" +
            "})();";

    private static final String DARK_MODE_JS =
            "(function() {" +
            "  var style = document.getElementById('__browser_dark_mode_style');" +
            "  if (!style) {" +
            "    style = document.createElement('style');" +
            "    style.id = '__browser_dark_mode_style';" +
            "    (document.head || document.documentElement).appendChild(style);" +
            "  }" +
            "  try {" +
            "    document.documentElement.style.setProperty('color-scheme', 'dark', 'important');" +
            "    document.documentElement.setAttribute('data-theme', 'dark');" +
            "    document.documentElement.setAttribute('data-color-mode', 'dark');" +
            "    document.documentElement.classList.remove('light');" +
            "    document.documentElement.classList.add('dark');" +
            "  } catch(e) {}" +
            "  function isAlreadyDark() {" +
            "    try {" +
            "      if (window.monaco || document.querySelector('.monaco-editor, .monaco-workbench, .cm-editor, .CodeMirror, [data-theme=\"dark\"]')) return true;" +
            "      var el = document.body || document.documentElement;" +
            "      var bg = window.getComputedStyle(el).backgroundColor;" +
            "      if (!bg || bg === 'transparent' || bg.indexOf('rgba(0, 0, 0, 0)') !== -1) {" +
            "        el = document.documentElement;" +
            "        bg = window.getComputedStyle(el).backgroundColor;" +
            "      }" +
            "      var match = bg.match(/rgba?\\((\\d+),\\s*(\\d+),\\s*(\\d+)/);" +
            "      if (match) {" +
            "        var r = parseInt(match[1]);" +
            "        var g = parseInt(match[2]);" +
            "        var b = parseInt(match[3]);" +
            "        return (0.299 * r + 0.587 * g + 0.114 * b) < 140;" +
            "      }" +
            "    } catch(e) {}" +
            "    return false;" +
            "  }" +
            "  if (isAlreadyDark()) {" +
            "    style.textContent = ':root, html, body { color-scheme: dark !important; }';" +
            "  } else {" +
            "    style.textContent = ':root, html { color-scheme: dark !important; } ' +" +
            "      'html, body { background-color: #121316 !important; color: #e6e8ec !important; } ' +" +
            "      'h1, h2, h3, h4, h5, h6, p, span, li, a, td, th { color-scheme: dark; } ' +" +
            "      'a { color: #828fff !important; } ' +" +
            "      'input:not([type=\"checkbox\"]):not([type=\"radio\"]), textarea, select { ' +" +
            "      '  background-color: #1c1d22 !important; color: #f0f2f5 !important; border-color: #353740 !important; ' +" +
            "      '} ' +" +
            "      '/* Protect code editors, media, and images from color distortion */ ' +" +
            "      '.monaco-editor, .monaco-workbench, .cm-editor, .CodeMirror, pre, code, img, video, canvas, svg { ' +" +
            "      '  color-scheme: dark; filter: none !important; ' +" +
            "      '}';" +
            "  }" +
            "})();";

    public static final String TERMUX_BRIDGE_JS =
            "(function() {" +
            "  if (window.__gTermuxDispatch) return;" +
            "  window.__gTermuxDispatch = function(action, key, code, keyCode, ctrl, alt, shift) {" +
            "    try {" +
            "      var el = document.activeElement || document.body;" +
            "      var term = window.term || window.terminal;" +
            "      if (!term) {" +
            "        var xterms = document.querySelectorAll('.xterm, .terminal');" +
            "        for (var i = 0; i < xterms.length; i++) {" +
            "          if (xterms[i].terminal) { term = xterms[i].terminal; break; }" +
            "        }" +
            "      }" +
            "      var ansiSeq = null;" +
            "      if (key === 'ArrowUp') ansiSeq = '\\x1b[A';" +
            "      else if (key === 'ArrowDown') ansiSeq = '\\x1b[B';" +
            "      else if (key === 'ArrowRight') ansiSeq = '\\x1b[C';" +
            "      else if (key === 'ArrowLeft') ansiSeq = '\\x1b[D';" +
            "      else if (key === 'Escape') ansiSeq = '\\x1b';" +
            "      else if (key === 'Tab') ansiSeq = '\\t';" +
            "      else if (key === 'Enter') ansiSeq = '\\r';" +
            "      else if (ctrl && (key === 'c' || key === 'C')) ansiSeq = '\\x03';" +
            "      else if (ctrl && (key === 'z' || key === 'Z')) ansiSeq = '\\x1a';" +
            "      else if (ctrl && (key === 'd' || key === 'D')) ansiSeq = '\\x04';" +
            "      else if (ctrl && (key === 'l' || key === 'L')) ansiSeq = '\\x0c';" +
            "      else if (ctrl && (key === 'a' || key === 'A')) ansiSeq = '\\x01';" +
            "      else if (ctrl && (key === 'e' || key === 'E')) ansiSeq = '\\x05';" +
            "      var eventInit = {" +
            "        key: key," +
            "        code: code," +
            "        keyCode: keyCode," +
            "        which: keyCode," +
            "        charCode: (key && key.length === 1) ? key.charCodeAt(0) : 0," +
            "        bubbles: true," +
            "        cancelable: true," +
            "        composed: true," +
            "        ctrlKey: !!ctrl," +
            "        altKey: !!alt," +
            "        shiftKey: !!shift" +
            "      };" +
            "      var target = el || document;" +
            "      if (target && target.tagName === 'IFRAME' && target.contentDocument) {" +
            "        try { target = target.contentDocument.activeElement || target.contentDocument.body; } catch(e) {}" +
            "      }" +
            "      var kd = new KeyboardEvent('keydown', eventInit);" +
            "      target.dispatchEvent(kd);" +
            "      if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA')) {" +
            "        var start = target.selectionStart;" +
            "        var end = target.selectionEnd;" +
            "        if (key === 'ArrowLeft') {" +
            "          var pos = Math.max(0, start - 1);" +
            "          target.setSelectionRange(pos, pos);" +
            "        } else if (key === 'ArrowRight') {" +
            "          var pos = Math.min(target.value.length, end + 1);" +
            "          target.setSelectionRange(pos, pos);" +
            "        } else if (key === 'Tab') {" +
            "          if (document.execCommand) { document.execCommand('insertText', false, '    '); }" +
            "          else { target.setRangeText('    ', start, end, 'end'); }" +
            "        } else if (action === 'insert' && key) {" +
            "          if (document.execCommand) { document.execCommand('insertText', false, key); }" +
            "          else { target.setRangeText(key, start, end, 'end'); }" +
            "        }" +
            "      }" +
            "      if (term && ansiSeq) {" +
            "        if (typeof term._core === 'object' && term._core._coreService) {" +
            "          term._core._coreService.triggerDataEvent(ansiSeq);" +
            "        } else if (typeof term.sendCustomData === 'function') {" +
            "          term.sendCustomData(ansiSeq);" +
            "        } else if (typeof term.writeInput === 'function') {" +
            "          term.writeInput(ansiSeq);" +
            "        } else if (typeof term.onData === 'function' && term.io) {" +
            "          term.io.sendString(ansiSeq);" +
            "        }" +
            "      }" +
            "      var ku = new KeyboardEvent('keyup', eventInit);" +
            "      target.dispatchEvent(ku);" +
            "    } catch(e) {" +
            "      console.error('Termux key dispatch error', e);" +
            "    }" +
            "  };" +
            "})();";

    public CustomWebViewClient(MainActivity activity, boolean isIncognito) {
        this.mActivity = activity;
        this.mIsIncognito = isIncognito;
        loadAssetScripts(activity);
    }

    private void loadAssetScripts(Context context) {
        try {
            InputStream is = context.getAssets().open("screenshare_bridge.js");
            byte[] buf = new byte[is.available()];
            is.read(buf);
            is.close();
            mBridgeScript = new String(buf, StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.e(TAG, "Failed loading screenshare_bridge.js from assets", e);
        }

        try {
            InputStream is = context.getAssets().open("eruda.min.js");
            byte[] buf = new byte[is.available()];
            is.read(buf);
            is.close();
            mErudaScript = new String(buf, StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.e(TAG, "Failed loading eruda.min.js from assets", e);
        }

        try {
            InputStream is = context.getAssets().open("desktop_optimizer.js");
            byte[] buf = new byte[is.available()];
            is.read(buf);
            is.close();
            mDesktopScript = new String(buf, StandardCharsets.UTF_8);
        } catch (Exception e) {
            Log.e(TAG, "Failed loading desktop_optimizer.js from assets", e);
        }
    }

    @Override
    public void onPageStarted(WebView view, String url, Bitmap favicon) {
        super.onPageStarted(view, url, favicon);

        if (isGoogleAuthUrl(url)) {
            view.setBackgroundColor(android.graphics.Color.WHITE);
            view.evaluateJavascript(GOOGLE_AUTH_STEALTH_JS, null);
            mActivity.onPageNavigationStarted(view, url);
            return;
        }

        if (mActivity.isDarkModeEnabled()) {
            view.setBackgroundColor(android.graphics.Color.parseColor("#121212"));
        } else {
            view.setBackgroundColor(android.graphics.Color.WHITE);
        }
        mActivity.flushCookies();
        if (mActivity.isDesktopSiteEnabled()) {
            injectDesktopOptimizer(view);
        }
        injectTermuxBridge(view);
        injectScreenShareBridge(view);
        injectBackgroundPlay(view);
        mActivity.onPageNavigationStarted(view, url);
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        if (request == null || request.getUrl() == null) return false;
        return handleUrlOverride(view, request.getUrl().toString());
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, String url) {
        return handleUrlOverride(view, url);
    }

    private boolean handleUrlOverride(WebView view, String url) {
        if (url == null) return false;
        if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file://") || url.startsWith("about:")) {
            return false; // let WebView handle internal navigation
        }
        try {
            Intent intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
            if (intent != null) {
                if (intent.resolveActivity(view.getContext().getPackageManager()) != null) {
                    view.getContext().startActivity(intent);
                    return true;
                }
                String fallbackUrl = intent.getStringExtra("browser_fallback_url");
                if (fallbackUrl != null && (fallbackUrl.startsWith("http://") || fallbackUrl.startsWith("https://"))) {
                    view.loadUrl(fallbackUrl);
                    return true;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error handling external URL scheme: " + url, e);
        }
        return true;
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        super.onPageFinished(view, url);

        if (isGoogleAuthUrl(url)) {
            view.setBackgroundColor(android.graphics.Color.WHITE);
            view.evaluateJavascript(GOOGLE_AUTH_STEALTH_JS, null);
            removeDarkModeCss(view);
            mActivity.onPageNavigationFinished(view, url);
            return;
        }

        if (mActivity.isDesktopSiteEnabled()) {
            injectDesktopOptimizer(view);
        }
        injectTermuxBridge(view);
        injectScreenShareBridge(view);
        injectBackgroundPlay(view);
        // Only auto-inject Eruda on the internal test suite to avoid breaking external site hydration
        if (url != null && url.startsWith("https://screenshare.internal")) {
            injectErudaConsole(view);
        }
        if (mActivity.isDarkModeEnabled()) {
            applyDarkModeCss(view);
        } else {
            removeDarkModeCss(view);
        }
        mActivity.onPageNavigationFinished(view, url);
    }

    public void injectDesktopOptimizer(WebView view) {
        if (view == null) return;
        String url = view.getUrl();
        if (isGoogleAuthUrl(url)) return;
        if (mActivity.isDesktopSiteEnabled() && mDesktopScript != null) {
            view.evaluateJavascript(mDesktopScript, null);
        }
    }

    public void injectTermuxBridge(WebView view) {
        if (view == null) return;
        String url = view.getUrl();
        if (isGoogleAuthUrl(url)) return;
        view.evaluateJavascript(TERMUX_BRIDGE_JS, null);
    }

    public void injectBackgroundPlay(WebView view) {
        if (view == null) return;
        String url = view.getUrl();
        if (isGoogleAuthUrl(url)) return;
        if (mActivity.isBackgroundPlayEnabled()) {
            view.evaluateJavascript(BACKGROUND_PLAY_JS, null);
        }
    }

    public void injectScreenShareBridge(WebView view) {
        if (view == null) return;
        String url = view.getUrl();
        if (isGoogleAuthUrl(url)) return;
        if (mBridgeScript != null) {
            view.evaluateJavascript(mBridgeScript, null);
        }
    }

    public void injectErudaConsole(WebView view) {
        if (mErudaScript != null) {
            String initScript = mErudaScript +
                    "\nif (window.eruda && !window.__erudaInitialized) {" +
                    "    window.eruda.init({ defaults: { displaySize: 60, transparency: 0.95 } });" +
                    "    window.__erudaInitialized = true;" +
                    "}";
            view.evaluateJavascript(initScript, null);
        }
    }

    public String getErudaScript() {
        return mErudaScript;
    }

    public void applyDarkModeCss(WebView view) {
        if (view == null) return;
        String url = view.getUrl();
        if (isGoogleAuthUrl(url)) {
            removeDarkModeCss(view);
            return;
        }
        view.setBackgroundColor(android.graphics.Color.parseColor("#121212"));
        view.evaluateJavascript(DARK_MODE_JS, null);
    }

    public void removeDarkModeCss(WebView view) {
        if (view == null) return;
        view.setBackgroundColor(android.graphics.Color.WHITE);
        String removeScript =
                "(function() {" +
                "  var style = document.getElementById('__browser_dark_mode_style');" +
                "  if (style) style.remove();" +
                "  try {" +
                "    document.documentElement.style.removeProperty('color-scheme');" +
                "    document.documentElement.style.filter = '';" +
                "    document.documentElement.setAttribute('data-theme', 'light');" +
                "    document.documentElement.setAttribute('data-color-mode', 'light');" +
                "    document.documentElement.classList.remove('dark');" +
                "    document.documentElement.classList.add('light');" +
                "  } catch(e) {}" +
                "})();";
        view.evaluateJavascript(removeScript, null);
    }

    /**
     * Chrome-grade SSL certificate validation
     */
    @Override
    public void onReceivedSslError(WebView view, final SslErrorHandler handler, final SslError error) {
        String reason = "Security certificate is invalid";
        switch (error.getPrimaryError()) {
            case SslError.SSL_EXPIRED:
                reason = "Certificate has expired";
                break;
            case SslError.SSL_IDMISMATCH:
                reason = "Hostname does not match certificate";
                break;
            case SslError.SSL_UNTRUSTED:
                reason = "Certificate authority is not trusted";
                break;
            case SslError.SSL_NOTYETVALID:
                reason = "Certificate is not yet valid";
                break;
        }

        final String finalReason = reason;
        mActivity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                new AlertDialog.Builder(mActivity)
                        .setIcon(R.drawable.ic_shield_warning)
                        .setTitle("Your connection is not private")
                        .setMessage("Attackers might be trying to steal your information from " + error.getUrl() +
                                "\n\nReason: " + finalReason + " (NET::ERR_CERT_COMMON_NAME_INVALID)")
                        .setPositiveButton("Back to Safety", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                handler.cancel();
                            }
                        })
                        .setNegativeButton("Advanced: Proceed Anyway", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                handler.proceed();
                            }
                        })
                        .setCancelable(false)
                        .show();
            }
        });
    }

    @Override
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        String url = request.getUrl().toString();

        // 1. Live Screen Capture JPEG Frame Interception for HTTPS pages
        if (url.startsWith("https://screenshare.internal/frame.jpg")) {
            byte[] frame = ScreenCaptureService.getLatestFrameBytes();
            if (frame == null || frame.length == 0) {
                frame = ScreenCaptureService.getPlaceholderBytes();
            }

            Map<String, String> headers = new HashMap<>();
            headers.put("Access-Control-Allow-Origin", "*");
            headers.put("Access-Control-Allow-Methods", "GET, OPTIONS");
            headers.put("Cache-Control", "no-cache, no-store, must-revalidate");
            headers.put("Pragma", "no-cache");
            headers.put("Expires", "0");

            return new WebResourceResponse("image/jpeg", "binary", 200, "OK", headers, new ByteArrayInputStream(frame));
        }

        // 2. Built-in Proctor & Screen Share Test Suite Interception
        if (url.startsWith("https://screenshare.internal/test") || url.equals("about:test") || url.startsWith("https://screenshare.internal/index.html")) {
            try {
                InputStream is = mActivity.getAssets().open("test_suite.html");
                Map<String, String> headers = new HashMap<>();
                headers.put("Content-Type", "text/html; charset=utf-8");
                headers.put("Access-Control-Allow-Origin", "*");
                return new WebResourceResponse("text/html", "utf-8", 200, "OK", headers, is);
            } catch (Exception e) {
                Log.e(TAG, "Error serving test_suite.html", e);
            }
        }

        return super.shouldInterceptRequest(view, request);
    }

    @Override
    public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
        boolean didCrash = (detail != null && detail.didCrash());
        Log.e(TAG, "onRenderProcessGone: didCrash=" + didCrash);
        try {
            if (view != null) {
                ViewGroup parent = (ViewGroup) view.getParent();
                if (parent != null) {
                    parent.removeView(view);
                }
                view.destroy();
            }
        } catch (Exception ignored) {}

        mActivity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                mActivity.handleRenderProcessCrashed();
            }
        });
        return true; // Prevents the host app from crashing!
    }
}
