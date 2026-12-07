package com.example.petportion;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class PortionStoreTest {
    private Context context;
    private String databaseName;

    @Before public void setup() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        databaseName = "test-portions-" + UUID.randomUUID() + ".db";
    }

    @After public void cleanup() {
        context.deleteDatabase(databaseName);
    }

    @Test public void upgradesVersionTwoAndKeepsExistingRows() {
        try (SQLiteDatabase old = context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null)) {
            old.execSQL("CREATE TABLE portions (_id INTEGER PRIMARY KEY AUTOINCREMENT, pet TEXT NOT NULL, "
                    + "breed TEXT NOT NULL, brand TEXT NOT NULL, weight TEXT NOT NULL)");
            old.execSQL("CREATE TABLE pet_profiles (_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "name TEXT NOT NULL, pet TEXT NOT NULL, breed TEXT NOT NULL, brand TEXT NOT NULL)");
            old.execSQL("CREATE TABLE feedings (_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "pet_name TEXT NOT NULL, pet TEXT NOT NULL, grams TEXT NOT NULL, fed_at INTEGER NOT NULL)");
            old.execSQL("INSERT INTO portions (pet,breed,brand,weight) VALUES ('CAT','Тест','Корм','4')");
            old.execSQL("INSERT INTO pet_profiles (name,pet,breed,brand) VALUES ('Мурзик','CAT','Тест','Корм')");
            old.setVersion(2);
        }

        try (PortionStore store = new PortionStore(context, databaseName)) {
            assertEquals("60", store.find(1).displayGrams());
            assertEquals("Мурзик", store.profile(1).name);
            assertNull(store.profile(1).photo);
            byte[] photo = {1, 2, 3};
            store.saveProfile(new PetProfile(1, "Мурзик", Pet.CAT, "Тест", "Корм", photo));
            assertArrayEquals(photo, store.profile(1).photo);
        }
    }

    @Test public void restoresSnapshotWithoutOverwritingConcurrentEdits() throws Exception {
        try (PortionStore store = new PortionStore(context, databaseName)) {
            SQLiteDatabase database = store.getWritableDatabase();
            String empty = CloudSnapshot.read(database);
            store.saveFeeding(new Feeding(0, "Бим", Pet.DOG, new BigDecimal("30"), 123));
            String filled = CloudSnapshot.read(database);

            assertFalse(CloudSnapshot.replaceIfUnchanged(database, empty, CloudSnapshot.hash(empty)));
            assertEquals(1, store.feedings().size());
            assertTrue(CloudSnapshot.replaceIfUnchanged(database, empty, CloudSnapshot.hash(filled)));
            assertTrue(store.feedings().isEmpty());
            assertTrue(CloudSnapshot.replaceIfUnchanged(database, filled, CloudSnapshot.hash(empty)));
            assertEquals("Бим", store.feedings().get(0).petName);
        }
    }
}
