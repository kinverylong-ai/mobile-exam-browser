package com.mobilescreenshare.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.WebView;
import android.widget.ImageView;
import android.widget.TextView;

public class TermuxKeyboardManager {
    private static final String TAG = "TermuxKeyboardManager";
    public static final String PREF_TERMUX_BAR = "termux_keyboard_bar_visible";

    private final MainActivity mActivity;
    private final View mBarContainer;
    private final SharedPreferences mPrefs;

    private TextView mBtnEsc;
    private TextView mBtnTab;
    private TextView mBtnCtrl;
    private TextView mBtnAlt;
    private TextView mBtnUp;
    private TextView mBtnDown;
    private TextView mBtnLeft;
    private TextView mBtnRight;
    private TextView mBtnCtrlC;
    private TextView mBtnCtrlZ;
    private TextView mBtnCtrlD;
    private TextView mBtnCtrlL;
    private TextView mBtnSlash;
    private TextView mBtnDash;
    private TextView mBtnPipe;
    private TextView mBtnTilde;
    private ImageView mBtnHide;

    private boolean mCtrlActive = false;
    private boolean mAltActive = false;

    public TermuxKeyboardManager(MainActivity activity, View barContainer) {
        this.mActivity = activity;
        this.mBarContainer = barContainer;
        this.mPrefs = activity.getSharedPreferences("browser_prefs", Context.MODE_PRIVATE);
        initViews();
        setupListeners();

        // Restore saved visibility (default to true)
        boolean isVisible = mPrefs.getBoolean(PREF_TERMUX_BAR, true);
        setBarVisibility(isVisible);
    }

    private void initViews() {
        if (mBarContainer == null) return;
        mBtnEsc = mBarContainer.findViewById(R.id.btnTermuxEsc);
        mBtnTab = mBarContainer.findViewById(R.id.btnTermuxTab);
        mBtnCtrl = mBarContainer.findViewById(R.id.btnTermuxCtrl);
        mBtnAlt = mBarContainer.findViewById(R.id.btnTermuxAlt);
        mBtnUp = mBarContainer.findViewById(R.id.btnTermuxUp);
        mBtnDown = mBarContainer.findViewById(R.id.btnTermuxDown);
        mBtnLeft = mBarContainer.findViewById(R.id.btnTermuxLeft);
        mBtnRight = mBarContainer.findViewById(R.id.btnTermuxRight);
        mBtnCtrlC = mBarContainer.findViewById(R.id.btnTermuxCtrlC);
        mBtnCtrlZ = mBarContainer.findViewById(R.id.btnTermuxCtrlZ);
        mBtnCtrlD = mBarContainer.findViewById(R.id.btnTermuxCtrlD);
        mBtnCtrlL = mBarContainer.findViewById(R.id.btnTermuxCtrlL);
        mBtnSlash = mBarContainer.findViewById(R.id.btnTermuxSlash);
        mBtnDash = mBarContainer.findViewById(R.id.btnTermuxDash);
        mBtnPipe = mBarContainer.findViewById(R.id.btnTermuxPipe);
        mBtnTilde = mBarContainer.findViewById(R.id.btnTermuxTilde);
        mBtnHide = mBarContainer.findViewById(R.id.btnTermuxHide);
    }

    private void setupListeners() {
        if (mBarContainer == null) return;

        if (mBtnEsc != null) {
            mBtnEsc.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendKey("Escape", "Escape", KeyEvent.KEYCODE_ESCAPE);
                }
            });
        }

        if (mBtnTab != null) {
            mBtnTab.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendKey("Tab", "Tab", KeyEvent.KEYCODE_TAB);
                }
            });
        }

        if (mBtnCtrl != null) {
            mBtnCtrl.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    toggleCtrl();
                }
            });
        }

        if (mBtnAlt != null) {
            mBtnAlt.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    toggleAlt();
                }
            });
        }

        if (mBtnUp != null) {
            mBtnUp.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendKey("ArrowUp", "ArrowUp", KeyEvent.KEYCODE_DPAD_UP);
                }
            });
        }

        if (mBtnDown != null) {
            mBtnDown.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendKey("ArrowDown", "ArrowDown", KeyEvent.KEYCODE_DPAD_DOWN);
                }
            });
        }

        if (mBtnLeft != null) {
            mBtnLeft.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendKey("ArrowLeft", "ArrowLeft", KeyEvent.KEYCODE_DPAD_LEFT);
                }
            });
        }

        if (mBtnRight != null) {
            mBtnRight.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendKey("ArrowRight", "ArrowRight", KeyEvent.KEYCODE_DPAD_RIGHT);
                }
            });
        }

        if (mBtnCtrlC != null) {
            mBtnCtrlC.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendDirectCtrl('c', "c", "KeyC", KeyEvent.KEYCODE_C);
                }
            });
        }

        if (mBtnCtrlZ != null) {
            mBtnCtrlZ.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendDirectCtrl('z', "z", "KeyZ", KeyEvent.KEYCODE_Z);
                }
            });
        }

        if (mBtnCtrlD != null) {
            mBtnCtrlD.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendDirectCtrl('d', "d", "KeyD", KeyEvent.KEYCODE_D);
                }
            });
        }

        if (mBtnCtrlL != null) {
            mBtnCtrlL.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    sendDirectCtrl('l', "l", "KeyL", KeyEvent.KEYCODE_L);
                }
            });
        }

        if (mBtnSlash != null) {
            mBtnSlash.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    insertCharacter("/");
                }
            });
        }

        if (mBtnDash != null) {
            mBtnDash.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    insertCharacter("-");
                }
            });
        }

        if (mBtnPipe != null) {
            mBtnPipe.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    insertCharacter("|");
                }
            });
        }

        if (mBtnTilde != null) {
            mBtnTilde.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    insertCharacter("~");
                }
            });
        }

        if (mBtnHide != null) {
            mBtnHide.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setBarVisibility(false);
                }
            });
        }
    }

    public boolean isCtrlActive() {
        return mCtrlActive;
    }

    public boolean isAltActive() {
        return mAltActive;
    }

    public void toggleCtrl() {
        mCtrlActive = !mCtrlActive;
        updateModifierUi();
    }

    public void toggleAlt() {
        mAltActive = !mAltActive;
        updateModifierUi();
    }

    public void unlatchCtrl() {
        if (mCtrlActive) {
            mCtrlActive = false;
            updateModifierUi();
        }
    }

    public void unlatchAlt() {
        if (mAltActive) {
            mAltActive = false;
            updateModifierUi();
        }
    }

    private void updateModifierUi() {
        if (mBtnCtrl != null) {
            mBtnCtrl.setBackgroundResource(mCtrlActive ? R.drawable.bg_termux_key_active : R.drawable.bg_termux_key);
            mBtnCtrl.setTextColor(mCtrlActive ? 0xFFFFFFFF : 0xFFF7F8F8);
        }
        if (mBtnAlt != null) {
            mBtnAlt.setBackgroundResource(mAltActive ? R.drawable.bg_termux_key_active : R.drawable.bg_termux_key);
            mBtnAlt.setTextColor(mAltActive ? 0xFFFFFFFF : 0xFFF7F8F8);
        }
    }

    public void sendKey(String keyName, String code, int keyCode) {
        WebView webView = mActivity.getActiveWebView();
        if (webView == null) return;

        boolean ctrl = mCtrlActive;
        boolean alt = mAltActive;

        // 1. Native Android KeyEvent dispatch
        int metaState = 0;
        if (ctrl) metaState |= KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        if (alt) metaState |= KeyEvent.META_ALT_ON | KeyEvent.META_ALT_LEFT_ON;

        long now = SystemClock.uptimeMillis();
        KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, metaState);
        KeyEvent up = new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, metaState);

        webView.dispatchKeyEvent(down);
        webView.dispatchKeyEvent(up);

        // 2. JavaScript DOM + Terminal Dispatch
        String js = String.format(
                "if (window.__gTermuxDispatch) { window.__gTermuxDispatch('key', '%s', '%s', %d, %b, %b, false); }",
                keyName, code, keyCode, ctrl, alt);
        webView.evaluateJavascript(js, null);

        // Termux-style unlatch after single key consumption
        if (ctrl) unlatchCtrl();
        if (alt) unlatchAlt();
    }

    public void sendDirectCtrl(char c, String keyName, String code, int keyCode) {
        WebView webView = mActivity.getActiveWebView();
        if (webView == null) return;

        int metaState = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        long now = SystemClock.uptimeMillis();
        KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, metaState);
        KeyEvent up = new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, metaState);

        webView.dispatchKeyEvent(down);
        webView.dispatchKeyEvent(up);

        String js = String.format(
                "if (window.__gTermuxDispatch) { window.__gTermuxDispatch('key', '%s', '%s', %d, true, false, false); }",
                keyName, code, keyCode);
        webView.evaluateJavascript(js, null);

        unlatchCtrl();
    }

    public void insertCharacter(final String ch) {
        WebView webView = mActivity.getActiveWebView();
        if (webView == null) return;

        // 1. Try DOM insertion
        String escaped = ch.replace("'", "\\'");
        String js = String.format(
                "if (window.__gTermuxDispatch) { window.__gTermuxDispatch('insert', '%s', '', 0, false, false, false); }",
                escaped);
        webView.evaluateJavascript(js, null);

        // 2. Fallback native key event if single char
        if (ch.length() == 1) {
            char c = ch.charAt(0);
            int keyCode = 0;
            if (c == '/') keyCode = KeyEvent.KEYCODE_SLASH;
            else if (c == '-') keyCode = KeyEvent.KEYCODE_MINUS;
            else if (c == '|') keyCode = KeyEvent.KEYCODE_BACKSLASH;
            else if (c == '~') keyCode = KeyEvent.KEYCODE_GRAVE;

            if (keyCode != 0) {
                long now = SystemClock.uptimeMillis();
                KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, (c == '|' || c == '~') ? KeyEvent.META_SHIFT_ON : 0);
                KeyEvent up = new KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, (c == '|' || c == '~') ? KeyEvent.META_SHIFT_ON : 0);
                webView.dispatchKeyEvent(down);
                webView.dispatchKeyEvent(up);
            }
        }
    }

    public void setBarVisibility(boolean visible) {
        if (mBarContainer != null) {
            mBarContainer.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
        if (mPrefs != null) {
            mPrefs.edit().putBoolean(PREF_TERMUX_BAR, visible).apply();
        }
    }

    public void toggleBarVisibility() {
        boolean current = isBarVisible();
        setBarVisibility(!current);
    }

    public boolean isBarVisible() {
        return mBarContainer != null && mBarContainer.getVisibility() == View.VISIBLE;
    }
}
