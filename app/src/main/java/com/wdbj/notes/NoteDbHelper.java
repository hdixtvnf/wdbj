package com.wdbj.notes;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class NoteDbHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "wdbj_notes.db";
    private static final int DB_VERSION = 1;

    public static final String TABLE_NOTES = "notes";
    public static final String COL_ID = "_id";
    public static final String COL_TITLE = "title";
    public static final String COL_CONTENT = "content";
    public static final String COL_UPDATED = "updated_at";

    public static class Note {
        public final long id;
        public final String title;
        public final String content;
        public final long updatedAt;

        public Note(long id, String title, String content, long updatedAt) {
            this.id = id;
            this.title = title;
            this.content = content;
            this.updatedAt = updatedAt;
        }
    }

    public NoteDbHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_NOTES + " ("
                + COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_TITLE + " TEXT NOT NULL DEFAULT '', "
                + COL_CONTENT + " TEXT NOT NULL DEFAULT '', "
                + COL_UPDATED + " INTEGER NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_NOTES);
        onCreate(db);
    }

    public long insertNote(String title, String content) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_TITLE, title);
        cv.put(COL_CONTENT, content);
        cv.put(COL_UPDATED, System.currentTimeMillis());
        return db.insert(TABLE_NOTES, null, cv);
    }

    public void updateNote(long id, String title, String content) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COL_TITLE, title);
        cv.put(COL_CONTENT, content);
        cv.put(COL_UPDATED, System.currentTimeMillis());
        db.update(TABLE_NOTES, cv, COL_ID + "=?", new String[]{String.valueOf(id)});
    }

    public void deleteNote(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_NOTES, COL_ID + "=?", new String[]{String.valueOf(id)});
    }

    public Note getNote(long id) {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.query(TABLE_NOTES, null, COL_ID + "=?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            if (c.moveToFirst()) {
                return new Note(
                        c.getLong(c.getColumnIndexOrThrow(COL_ID)),
                        c.getString(c.getColumnIndexOrThrow(COL_TITLE)),
                        c.getString(c.getColumnIndexOrThrow(COL_CONTENT)),
                        c.getLong(c.getColumnIndexOrThrow(COL_UPDATED))
                );
            }
        }
        return null;
    }

    public List<Note> getAllNotes(String query) {
        List<Note> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        String selection = null;
        String[] args = null;
        if (query != null && !query.trim().isEmpty()) {
            String q = "%" + query.trim() + "%";
            selection = COL_TITLE + " LIKE ? OR " + COL_CONTENT + " LIKE ?";
            args = new String[]{q, q};
        }
        try (Cursor c = db.query(TABLE_NOTES, null, selection, args, null, null, COL_UPDATED + " DESC")) {
            int idxId = c.getColumnIndexOrThrow(COL_ID);
            int idxTitle = c.getColumnIndexOrThrow(COL_TITLE);
            int idxContent = c.getColumnIndexOrThrow(COL_CONTENT);
            int idxUpdated = c.getColumnIndexOrThrow(COL_UPDATED);
            while (c.moveToNext()) {
                list.add(new Note(
                        c.getLong(idxId),
                        c.getString(idxTitle),
                        c.getString(idxContent),
                        c.getLong(idxUpdated)
                ));
            }
        }
        return list;
    }
}
