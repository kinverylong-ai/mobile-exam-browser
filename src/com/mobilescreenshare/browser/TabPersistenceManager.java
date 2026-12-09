package com.mobilescreenshare.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Parcel;
import android.util.Log;
import android.webkit.WebView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

public class TabPersistenceManager {
    private static final String TAG = "TabPersistenceManager";
    private static final String PREF_NAME = "GBrowserTabPersistence";
    private static final String KEY_TABS_JSON = "saved_tabs_json";
    private static final String KEY_ACTIVE_INDEX = "saved_active_index";

    public static class SavedTabInfo {
        public final int id;
        public final String url;
        public final String title;
        public final boolean hasStateFile;

        public SavedTabInfo(int id, String url, String title, boolean hasStateFile) {
            this.id = id;
            this.url = url;
            this.title = title;
            this.hasStateFile = hasStateFile;
        }
    }

    public static class SavedStateResult {
        public final int activeIndex;
        public final List<SavedTabInfo> tabs;

        public SavedStateResult(int activeIndex, List<SavedTabInfo> tabs) {
            this.activeIndex = activeIndex;
            this.tabs = tabs;
        }
    }

    private static File getStateDir(Context context) {
        File dir = new File(context.getFilesDir(), "tab_states");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static File getStateFile(Context context, int tabId) {
        return new File(getStateDir(context), "tab_" + tabId + ".bin");
    }

    public static synchronized void saveTabs(Context context, List<BrowserTab> tabs, int activeTabIndex) {
        if (context == null || tabs == null) return;
        try {
            JSONArray tabsArray = new JSONArray();
            File stateDir = getStateDir(context);

            int savedActiveIndex = 0;
            int standardTabCount = 0;

            for (int i = 0; i < tabs.size(); i++) {
                BrowserTab tab = tabs.get(i);
                // Incognito tabs must NEVER be saved to persistent storage
                if (tab.isIncognito()) continue;

                WebView wv = tab.getWebView();
                String url = tab.getUrl();
                if (url == null || url.trim().isEmpty() || url.equals("about:blank")) {
                    if (wv != null && wv.getUrl() != null && !wv.getUrl().isEmpty()) {
                        url = wv.getUrl();
                    }
                }
                if (url == null || url.trim().isEmpty() || url.equals("about:blank")) {
                    continue;
                }

                String title = tab.getTitle();
                int tabId = tab.getId();
                boolean stateSaved = false;

                // Save back/forward state bundle to file
                if (wv != null) {
                    try {
                        Bundle bundle = new Bundle();
                        if (wv.saveState(bundle) != null) {
                            Parcel parcel = Parcel.obtain();
                            bundle.writeToParcel(parcel, 0);
                            byte[] bytes = parcel.marshall();
                            parcel.recycle();

                            File file = getStateFile(context, tabId);
                            FileOutputStream fos = new FileOutputStream(file);
                            fos.write(bytes);
                            fos.flush();
                            fos.close();
                            stateSaved = true;
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error saving state bundle for tab " + tabId, e);
                    }
                }

                JSONObject obj = new JSONObject();
                obj.put("id", tabId);
                obj.put("url", url);
                obj.put("title", title);
                obj.put("hasStateFile", stateSaved);
                tabsArray.put(obj);

                if (i == activeTabIndex) {
                    savedActiveIndex = standardTabCount;
                }
                standardTabCount++;
            }

            SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            prefs.edit()
                    .putString(KEY_TABS_JSON, tabsArray.toString())
                    .putInt(KEY_ACTIVE_INDEX, savedActiveIndex)
                    .apply();

            Log.d(TAG, "Saved " + tabsArray.length() + " tabs to persistent storage (active index=" + savedActiveIndex + ")");
        } catch (Exception e) {
            Log.e(TAG, "Failed to save tabs state", e);
        }
    }

    public static synchronized SavedStateResult loadSavedTabs(Context context) {
        if (context == null) return null;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            String jsonStr = prefs.getString(KEY_TABS_JSON, null);
            if (jsonStr == null || jsonStr.trim().isEmpty()) return null;

            JSONArray arr = new JSONArray(jsonStr);
            if (arr.length() == 0) return null;

            List<SavedTabInfo> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                int id = obj.optInt("id", i + 1);
                String url = obj.optString("url", "https://www.google.com");
                String title = obj.optString("title", "New Tab");
                boolean hasStateFile = obj.optBoolean("hasStateFile", false);
                list.add(new SavedTabInfo(id, url, title, hasStateFile));
            }

            int activeIndex = prefs.getInt(KEY_ACTIVE_INDEX, 0);
            if (activeIndex < 0 || activeIndex >= list.size()) {
                activeIndex = 0;
            }

            return new SavedStateResult(activeIndex, list);
        } catch (Exception e) {
            Log.e(TAG, "Error loading saved tabs", e);
            return null;
        }
    }

    public static boolean restoreTabState(Context context, int tabId, WebView webView) {
        if (context == null || webView == null) return false;
        File file = getStateFile(context, tabId);
        if (!file.exists() || file.length() == 0) return false;

        FileInputStream fis = null;
        try {
            fis = new FileInputStream(file);
            byte[] bytes = new byte[(int) file.length()];
            int read = fis.read(bytes);
            if (read <= 0) return false;

            Parcel parcel = Parcel.obtain();
            parcel.unmarshall(bytes, 0, bytes.length);
            parcel.setDataPosition(0);
            Bundle bundle = new Bundle();
            bundle.readFromParcel(parcel);
            parcel.recycle();

            return webView.restoreState(bundle) != null;
        } catch (Exception e) {
            Log.e(TAG, "Error restoring state bundle for tab " + tabId, e);
            return false;
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Exception ignored) {}
            }
        }
    }

    public static void deleteTabStateFile(Context context, int tabId) {
        if (context == null) return;
        try {
            File file = getStateFile(context, tabId);
            if (file.exists()) file.delete();
        } catch (Exception ignored) {}
    }

    public static void clearAllSavedTabs(Context context) {
        if (context == null) return;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            prefs.edit().clear().apply();
            File stateDir = getStateDir(context);
            File[] files = stateDir.listFiles();
            if (files != null) {
                for (File f : files) f.delete();
            }
        } catch (Exception ignored) {}
    }
}
