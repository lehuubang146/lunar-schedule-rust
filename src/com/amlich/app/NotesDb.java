package com.amlich.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Zero-dependency SQLite storage for date-scoped notes and to-dos.
 */
public final class NotesDb extends SQLiteOpenHelper {
    private static final String DB_NAME = "amlich_notes.db";
    private static final int DB_VERSION = 1;

    private static final String TABLE = "notes";
    private static final String COL_ID = "id";
    private static final String COL_DATE = "date_key";
    private static final String COL_TITLE = "title";
    private static final String COL_DONE = "done";
    private static final String COL_REMIND = "remind_enabled";
    private static final String COL_HOUR = "remind_hour";
    private static final String COL_MINUTE = "remind_minute";

    private static NotesDb instance;

    public static synchronized NotesDb get(Context ctx) {
        if (instance == null) {
            instance = new NotesDb(ctx.getApplicationContext());
        }
        return instance;
    }

    private NotesDb(Context ctx) {
        super(ctx, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_DATE + " TEXT NOT NULL, "
                + COL_TITLE + " TEXT NOT NULL, "
                + COL_DONE + " INTEGER NOT NULL DEFAULT 0, "
                + COL_REMIND + " INTEGER NOT NULL DEFAULT 1, "
                + COL_HOUR + " INTEGER NOT NULL DEFAULT 7, "
                + COL_MINUTE + " INTEGER NOT NULL DEFAULT 0"
                + ")");
        db.execSQL("CREATE INDEX idx_notes_date ON " + TABLE + "(" + COL_DATE + ")");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Future migrations go here without dropping user notes.
    }

    public long insert(String dateKey, String title, boolean remindEnabled, int hour, int minute) {
        ContentValues cv = new ContentValues();
        cv.put(COL_DATE, dateKey);
        cv.put(COL_TITLE, title);
        cv.put(COL_DONE, 0);
        cv.put(COL_REMIND, remindEnabled ? 1 : 0);
        cv.put(COL_HOUR, hour);
        cv.put(COL_MINUTE, minute);
        return getWritableDatabase().insertOrThrow(TABLE, null, cv);
    }

    public void setDone(long id, boolean done) {
        ContentValues cv = new ContentValues();
        cv.put(COL_DONE, done ? 1 : 0);
        getWritableDatabase().update(TABLE, cv, COL_ID + "=?", new String[]{String.valueOf(id)});
    }

    public void delete(long id) {
        getWritableDatabase().delete(TABLE, COL_ID + "=?", new String[]{String.valueOf(id)});
    }

    public NoteItem getById(long id) {
        try (Cursor c = getReadableDatabase().query(
                TABLE, null, COL_ID + "=?", new String[]{String.valueOf(id)},
                null, null, null)) {
            if (c.moveToFirst()) {
                return fromCursor(c);
            }
            return null;
        }
    }

    public List<NoteItem> getForDate(String dateKey) {
        List<NoteItem> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(
                TABLE, null, COL_DATE + "=?", new String[]{dateKey},
                null, null, COL_DONE + " ASC, " + COL_HOUR + " ASC, " + COL_MINUTE + " ASC, " + COL_ID + " ASC")) {
            while (c.moveToNext()) {
                out.add(fromCursor(c));
            }
        }
        return out;
    }

    /**
     * Returns solar day numbers (1..31) in the given month that have at least one note.
     */
    public Set<Integer> getDaysWithNotes(int year, int month) {
        Set<Integer> days = new HashSet<>();
        String prefix = String.format(java.util.Locale.US, "%04d-%02d-%%", year, month);
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT DISTINCT " + COL_DATE + " FROM " + TABLE + " WHERE " + COL_DATE + " LIKE ?",
                new String[]{prefix})) {
            while (c.moveToNext()) {
                String key = c.getString(0);
                if (key != null && key.length() == 10) {
                    try {
                        days.add(Integer.parseInt(key.substring(8, 10)));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return days;
    }

    public int countPendingForDate(String dateKey) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM " + TABLE + " WHERE " + COL_DATE + "=? AND " + COL_DONE + "=0",
                new String[]{dateKey})) {
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
            return 0;
        }
    }

    public String getFirstPendingTitleForDate(String dateKey) {
        try (Cursor c = getReadableDatabase().query(
                TABLE, new String[]{COL_TITLE},
                COL_DATE + "=? AND " + COL_DONE + "=0", new String[]{dateKey},
                null, null, COL_HOUR + " ASC, " + COL_MINUTE + " ASC, " + COL_ID + " ASC", "1")) {
            if (c.moveToFirst()) {
                return c.getString(0);
            }
            return null;
        }
    }

    public List<NoteItem> getAllPendingReminders() {
        List<NoteItem> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(
                TABLE, null,
                COL_DONE + "=0 AND " + COL_REMIND + "=1", null,
                null, null, COL_DATE + " ASC, " + COL_HOUR + " ASC, " + COL_MINUTE + " ASC")) {
            while (c.moveToNext()) {
                out.add(fromCursor(c));
            }
        }
        return out;
    }

    private static NoteItem fromCursor(Cursor c) {
        return new NoteItem(
                c.getLong(c.getColumnIndexOrThrow(COL_ID)),
                c.getString(c.getColumnIndexOrThrow(COL_DATE)),
                c.getString(c.getColumnIndexOrThrow(COL_TITLE)),
                c.getInt(c.getColumnIndexOrThrow(COL_DONE)) != 0,
                c.getInt(c.getColumnIndexOrThrow(COL_REMIND)) != 0,
                c.getInt(c.getColumnIndexOrThrow(COL_HOUR)),
                c.getInt(c.getColumnIndexOrThrow(COL_MINUTE))
        );
    }
}
