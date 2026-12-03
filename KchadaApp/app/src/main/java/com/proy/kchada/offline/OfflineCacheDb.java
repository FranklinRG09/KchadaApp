package com.proy.kchada.offline;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public final class OfflineCacheDb extends SQLiteOpenHelper {
    private static final String DATABASE = "kchada_offline.db";
    private static volatile OfflineCacheDb instance;

    public static OfflineCacheDb get(Context context) {
        if (instance == null) {
            synchronized (OfflineCacheDb.class) {
                if (instance == null) instance = new OfflineCacheDb(context);
            }
        }
        return instance;
    }
    private static final String TABLE = "snapshots";
    private static final long MAX_CACHE_BYTES = 24_000_000L;
    private static final int MAX_ENTRIES = 250;

    public OfflineCacheDb(Context context) {
        super(context.getApplicationContext(), DATABASE, null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE snapshots (account TEXT NOT NULL, url TEXT NOT NULL, "
                + "payload TEXT NOT NULL, updated_at INTEGER NOT NULL, "
                + "PRIMARY KEY(account, url))");
        db.execSQL("CREATE INDEX index_cache_recent ON snapshots(account, updated_at DESC)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int previous, int current) {}

    public synchronized void put(String account, String url, String payload) {
        if (payload == null || payload.isBlank()) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put("account", account);
        values.put("url", url);
        values.put("payload", payload);
        values.put("updated_at", System.currentTimeMillis());
        db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE);
        try (Cursor cursor = db.rawQuery("SELECT COUNT(*), COALESCE(SUM(LENGTH(payload)), 0) "
                + "FROM snapshots WHERE account = ?", new String[]{account})) {
            if (cursor.moveToFirst() && (cursor.getInt(0) > MAX_ENTRIES || cursor.getLong(1) > MAX_CACHE_BYTES)) {
                db.execSQL("DELETE FROM snapshots WHERE rowid IN (SELECT rowid FROM snapshots "
                                + "WHERE account = ? ORDER BY updated_at ASC LIMIT 25)",
                        new Object[]{account});
            }
        }
    }

    public synchronized String get(String account, String url) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(TABLE, new String[]{"payload"},
                "account = ? AND url = ?", new String[]{account, url},
                null, null, null)) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }

    public synchronized void deleteMatching(String account, String path) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE, "account = ? AND url LIKE ?",
                new String[]{account, "%" + path + "%"});
    }
}
