package com.example.petportion;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class CloudSnapshot {
    private static final String[] TABLES = {"portions", "pet_profiles", "feedings"};
    private static final String[][] COLUMNS = {
            {"_id", "pet", "breed", "brand", "weight"},
            {"_id", "name", "pet", "breed", "brand", "photo"},
            {"_id", "pet_name", "pet", "grams", "fed_at"}
    };
    static final int MAX_BYTES = 8 * 1024 * 1024;

    private CloudSnapshot() {}

    static String read(SQLiteDatabase database) throws JSONException {
        database.beginTransaction();
        try {
            String result = readInTransaction(database);
            database.setTransactionSuccessful();
            return result;
        } finally {
            database.endTransaction();
        }
    }

    private static String readInTransaction(SQLiteDatabase database) throws JSONException {
        JSONObject data = new JSONObject().put("schema", 1);
        for (int index = 0; index < TABLES.length; index++) {
            JSONArray rows = new JSONArray();
            try (Cursor cursor = database.query(TABLES[index], COLUMNS[index],
                    null, null, null, null, "_id")) {
                while (cursor.moveToNext()) {
                    JSONArray row = new JSONArray();
                    for (int column = 0; column < cursor.getColumnCount(); column++) {
                        switch (cursor.getType(column)) {
                            case Cursor.FIELD_TYPE_NULL:
                                row.put(JSONObject.NULL);
                                break;
                            case Cursor.FIELD_TYPE_INTEGER:
                                row.put(cursor.getLong(column));
                                break;
                            case Cursor.FIELD_TYPE_BLOB:
                                row.put(Base64.encodeToString(cursor.getBlob(column), Base64.NO_WRAP));
                                break;
                            default:
                                row.put(cursor.getString(column));
                                break;
                        }
                    }
                    rows.put(row);
                }
            }
            data.put(TABLES[index], rows);
        }
        return data.toString();
    }

    static boolean replaceIfUnchanged(SQLiteDatabase database, String payload, String expectedHash)
            throws JSONException {
        validateSize(payload);
        JSONObject data = new JSONObject(payload);
        if (data.getInt("schema") != 1) {
            throw new JSONException("Unknown snapshot format");
        }
        database.beginTransaction();
        try {
            if (!hash(readInTransaction(database)).equals(expectedHash)) {
                return false;
            }
            for (int index = 0; index < TABLES.length; index++) {
                String table = TABLES[index];
                database.delete(table, null, null);
                JSONArray rows = data.getJSONArray(table);
                for (int row = 0; row < rows.length(); row++) {
                    database.insertOrThrow(table, null,
                            values(COLUMNS[index], rows.getJSONArray(row)));
                }
            }
            database.setTransactionSuccessful();
            return true;
        } finally {
            database.endTransaction();
        }
    }

    private static ContentValues values(String[] columns, JSONArray row) throws JSONException {
        if (columns.length != row.length() || row.getLong(0) <= 0) {
            throw new JSONException("Invalid row");
        }
        ContentValues values = new ContentValues();
        for (int column = 0; column < columns.length; column++) {
            String name = columns[column];
            if (name.equals("photo")) {
                if (row.isNull(column)) {
                    values.putNull(name);
                } else {
                    byte[] photo = Base64.decode(row.getString(column), Base64.NO_WRAP);
                    if (photo.length > 200_000) {
                        throw new JSONException("Invalid photo");
                    }
                    values.put(name, photo);
                }
            } else if (name.equals("_id") || name.equals("fed_at")) {
                values.put(name, row.getLong(column));
            } else {
                String value = row.getString(column);
                if (name.equals("pet")) {
                    Pet.valueOf(value);
                }
                if ((name.equals("grams") || name.equals("weight"))
                        && Portion.parseWeight(value) == null) {
                    throw new JSONException("Invalid amount");
                }
                values.put(name, value);
            }
        }
        return values;
    }

    static boolean empty(String payload) throws JSONException {
        JSONObject data = new JSONObject(payload);
        for (String table : TABLES) {
            if (data.getJSONArray(table).length() != 0) {
                return false;
            }
        }
        return true;
    }

    static void validateSize(String payload) throws JSONException {
        if (payload.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new JSONException("Snapshot exceeds size limit");
        }
    }

    static String hash(String payload) {
        try {
            return Base64.encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
