package com.example.petportion;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class PortionStore extends SQLiteOpenHelper {
    private static final String TABLE = "portions";
    private static final String[] COLUMNS = {"_id", "pet", "breed", "brand", "weight"};

    private final Context context;

    PortionStore(Context context) {
        this(context, AccountStore.databaseName(context));
    }

    PortionStore(Context context, String databaseName) {
        super(context.getApplicationContext(), databaseName, null, 3);
        this.context = context.getApplicationContext();
    }

    @Override public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE portions (_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "pet TEXT NOT NULL, breed TEXT NOT NULL, brand TEXT NOT NULL, weight TEXT NOT NULL)");
        createFeedingTables(database);
    }

    @Override public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        if (oldVersion == 2) {
            database.execSQL("ALTER TABLE pet_profiles ADD COLUMN photo BLOB");
        }
        if (oldVersion < 2) {
            createFeedingTables(database);
        }
    }

    long add(Portion portion) {
        ContentValues values = new ContentValues();
        values.put("pet", portion.pet.name());
        values.put("breed", portion.breed);
        values.put("brand", portion.brand);
        values.put("weight", portion.weight.toPlainString());
        long id = getWritableDatabase().insertOrThrow(TABLE, null, values);
        CloudSync.auto(context);
        return id;
    }

    boolean updateWeight(long id, BigDecimal weight) {
        ContentValues values = new ContentValues();
        values.put("weight", weight.toPlainString());
        boolean updated = getWritableDatabase().update(TABLE, values, "_id = ?", args(id)) == 1;
        if (updated) {
            CloudSync.auto(context);
        }
        return updated;
    }

    void delete(long id) {
        getWritableDatabase().delete(TABLE, "_id = ?", args(id));
        CloudSync.auto(context);
    }

    Portion find(long id) {
        try (Cursor cursor = getReadableDatabase().query(TABLE, COLUMNS, "_id = ?",
                args(id), null, null, null)) {
            return cursor.moveToFirst() ? readPortion(cursor) : null;
        }
    }

    List<Entry> list() {
        List<Entry> entries = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query(TABLE, COLUMNS, null, null,
                null, null, "_id DESC")) {
            while (cursor.moveToNext()) {
                entries.add(new Entry(cursor.getLong(0), readPortion(cursor)));
            }
        }
        return entries;
    }

    private static void createFeedingTables(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE pet_profiles (_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, pet TEXT NOT NULL, breed TEXT NOT NULL, brand TEXT NOT NULL, photo BLOB)");
        database.execSQL("CREATE TABLE feedings (_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "pet_name TEXT NOT NULL, pet TEXT NOT NULL, grams TEXT NOT NULL, fed_at INTEGER NOT NULL)");
    }

    long saveProfile(PetProfile profile) {
        ContentValues values = new ContentValues();
        values.put("name", profile.name);
        values.put("pet", profile.pet.name());
        values.put("breed", profile.breed);
        values.put("brand", profile.brand);
        values.put("photo", profile.photo);
        SQLiteDatabase database = getWritableDatabase();
        long id = profile.id;
        if (id == 0) {
            id = database.insertOrThrow("pet_profiles", null, values);
        } else {
            database.update("pet_profiles", values, "_id = ?", args(id));
        }
        CloudSync.auto(context);
        return id;
    }

    PetProfile profile(long id) {
        try (Cursor cursor = queryProfiles("_id = ?", args(id), true)) {
            return cursor.moveToFirst() ? readProfile(cursor) : null;
        }
    }

    List<PetProfile> profiles() {
        List<PetProfile> profiles = new ArrayList<>();
        try (Cursor cursor = queryProfiles(null, null, false)) {
            while (cursor.moveToNext()) {
                profiles.add(readProfile(cursor));
            }
        }
        return profiles;
    }

    void deleteProfile(long id) {
        getWritableDatabase().delete("pet_profiles", "_id = ?", args(id));
        CloudSync.auto(context);
    }

    private Cursor queryProfiles(String selection, String[] selectionArgs, boolean photo) {
        return getReadableDatabase().query("pet_profiles",
                new String[]{"_id", "name", "pet", "breed", "brand", photo ? "photo" : "NULL"}, selection,
                selectionArgs, null, null, "name COLLATE NOCASE, _id");
    }

    private static PetProfile readProfile(Cursor cursor) {
        return new PetProfile(cursor.getLong(0), cursor.getString(1),
                Pet.valueOf(cursor.getString(2)), cursor.getString(3), cursor.getString(4), cursor.getBlob(5));
    }

    List<Feeding> feedings() {
        List<Feeding> entries = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("feedings",
                new String[]{"_id", "pet_name", "pet", "grams", "fed_at"},
                null, null, null, null, "fed_at DESC, _id DESC")) {
            while (cursor.moveToNext()) {
                entries.add(new Feeding(cursor.getLong(0), cursor.getString(1),
                        Pet.valueOf(cursor.getString(2)), new BigDecimal(cursor.getString(3)),
                        cursor.getLong(4)));
            }
        }
        return entries;
    }

    void saveFeeding(Feeding feeding) {
        ContentValues values = new ContentValues();
        values.put("pet_name", feeding.petName);
        values.put("pet", feeding.pet.name());
        values.put("grams", feeding.grams.toPlainString());
        values.put("fed_at", feeding.timestamp);
        SQLiteDatabase database = getWritableDatabase();
        if (feeding.id == 0) {
            database.insertOrThrow("feedings", null, values);
        } else {
            database.update("feedings", values, "_id = ?", args(feeding.id));
        }
        CloudSync.auto(context);
    }

    void deleteFeeding(long id) {
        getWritableDatabase().delete("feedings", "_id = ?", args(id));
        CloudSync.auto(context);
    }

    private static String[] args(long id) {
        return new String[]{Long.toString(id)};
    }

    private static Portion readPortion(Cursor cursor) {
        return new Portion(Pet.valueOf(cursor.getString(1)), cursor.getString(2),
                cursor.getString(3), new BigDecimal(cursor.getString(4)));
    }

    static final class Entry {
        final long id;
        final Portion portion;

        Entry(long id, Portion portion) {
            this.id = id;
            this.portion = portion;
        }
    }
}
