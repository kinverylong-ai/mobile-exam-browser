package com.mobilescreenshare.browser;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;

public class HistoryManager extends SQLiteOpenHelper {
    private static final String TAG = "HistoryManager";
    private static final String DB_NAME = "browser_history.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE_HISTORY = "history_entries";

    private static final String COL_ID = "_id";
    private static final String COL_TITLE = "title";
    private static final String COL_URL = "url";
    private static final String COL_TIMESTAMP = "timestamp";

    private static HistoryManager sInstance;

    public static synchronized HistoryManager getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new HistoryManager(context.getApplicationContext());
        }
        return sInstance;
    }

    private HistoryManager(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String sql = "CREATE TABLE " + TABLE_HISTORY + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_TITLE + " TEXT, "
                + COL_URL + " TEXT NOT NULL, "
                + COL_TIMESTAMP + " INTEGER NOT NULL)";
        db.execSQL(sql);
        db.execSQL("CREATE INDEX idx_history_url ON " + TABLE_HISTORY + " (" + COL_URL + ")");
        db.execSQL("CREATE INDEX idx_history_time ON " + TABLE_HISTORY + " (" + COL_TIMESTAMP + " DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_HISTORY);
        onCreate(db);
    }

    public synchronized void addEntry(String title, String url) {
        if (url == null || url.trim().isEmpty()) return;
        String trimmedUrl = url.trim();

        // Skip internal/empty schemes
        if (trimmedUrl.startsWith("about:") || trimmedUrl.startsWith("https://screenshare.internal")) {
            return;
        }

        String safeTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : trimmedUrl;
        long now = System.currentTimeMillis();

        SQLiteDatabase db = null;
        Cursor cursor = null;
        try {
            db = getWritableDatabase();

            // Deduplicate if identical to recent entry (within 30 seconds)
            cursor = db.query(TABLE_HISTORY, new String[]{COL_ID, COL_TIMESTAMP},
                    COL_URL + " = ?", new String[]{trimmedUrl},
                    null, null, COL_TIMESTAMP + " DESC", "1");

            if (cursor != null && cursor.moveToFirst()) {
                long lastTime = cursor.getLong(cursor.getColumnIndexOrThrow(COL_TIMESTAMP));
                long lastId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID));
                if (now - lastTime < 30000) {
                    ContentValues cv = new ContentValues();
                    cv.put(COL_TITLE, safeTitle);
                    cv.put(COL_TIMESTAMP, now);
                    db.update(TABLE_HISTORY, cv, COL_ID + " = ?", new String[]{String.valueOf(lastId)});
                    return;
                }
            }

            ContentValues values = new ContentValues();
            values.put(COL_TITLE, safeTitle);
            values.put(COL_URL, trimmedUrl);
            values.put(COL_TIMESTAMP, now);
            db.insert(TABLE_HISTORY, null, values);

            // Cap history size to 3000 entries
            db.execSQL("DELETE FROM " + TABLE_HISTORY + " WHERE " + COL_ID + " IN ("
                    + "SELECT " + COL_ID + " FROM " + TABLE_HISTORY
                    + " ORDER BY " + COL_TIMESTAMP + " DESC LIMIT -1 OFFSET 3000)");
        } catch (Exception e) {
            Log.e(TAG, "Error adding history entry", e);
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    public synchronized List<HistoryItem> getAllEntries(int limit) {
        List<HistoryItem> list = new ArrayList<>();
        SQLiteDatabase db = null;
        Cursor cursor = null;
        try {
            db = getReadableDatabase();
            String limitStr = (limit > 0) ? String.valueOf(limit) : "500";
            cursor = db.query(TABLE_HISTORY, null, null, null, null, null, COL_TIMESTAMP + " DESC", limitStr);

            if (cursor != null && cursor.moveToFirst()) {
                int idIdx = cursor.getColumnIndexOrThrow(COL_ID);
                int titleIdx = cursor.getColumnIndexOrThrow(COL_TITLE);
                int urlIdx = cursor.getColumnIndexOrThrow(COL_URL);
                int timeIdx = cursor.getColumnIndexOrThrow(COL_TIMESTAMP);

                do {
                    long id = cursor.getLong(idIdx);
                    String title = cursor.getString(titleIdx);
                    String url = cursor.getString(urlIdx);
                    long time = cursor.getLong(timeIdx);
                    list.add(new HistoryItem(id, title, url, time));
                } while (cursor.moveToNext());
            }
        } catch (Exception e) {
            Log.e(TAG, "Error reading history", e);
        } finally {
            if (cursor != null) cursor.close();
        }
        return list;
    }

    public synchronized void clearHistory() {
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.delete(TABLE_HISTORY, null, null);
        } catch (Exception e) {
            Log.e(TAG, "Error clearing history", e);
        }
    }

    public synchronized void deleteEntry(long id) {
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.delete(TABLE_HISTORY, COL_ID + " = ?", new String[]{String.valueOf(id)});
        } catch (Exception e) {
            Log.e(TAG, "Error deleting history entry: " + id, e);
        }
    }
}
