package com.example.petportion;

import org.junit.Test;

import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DiaryEntriesTest {
    @Test public void searchesCaseInsensitivelyFiltersAndOrders() {
        Feeding ham = feeding(1, "Рыжик", Pet.HAMSTER, 7, 1000);
        Feeding catOld = feeding(2, "Рыжик", Pet.CAT, 28, 2000);
        Feeding catNew = feeding(3, "Рыжик", Pet.CAT, 20, 3000);
        Feeding dog = feeding(4, "Бим", Pet.DOG, 100, 4000);
        List<Feeding> all = Arrays.asList(ham, catOld, catNew, dog);

        assertEquals(Arrays.asList(catNew, catOld),
                DiaryEntries.visible(all, " РЫЖ ", Pet.CAT, DiaryEntries.Order.NEWEST));
        assertEquals(Arrays.asList(ham, catOld, catNew),
                DiaryEntries.visible(all, "рыж", null, DiaryEntries.Order.OLDEST));
        assertEquals(Arrays.asList(dog, catOld, catNew, ham),
                DiaryEntries.visible(all, "", null, DiaryEntries.Order.MOST_FOOD));
    }

    @Test public void quotesCsvCellsAndPreventsSpreadsheetFormulas() throws Exception {
        StringWriter writer = new StringWriter();
        DiaryEntries.export(writer,
                Collections.singletonList(feeding(1, "=name,\"x\"", Pet.CAT, 25, 0)),
                "name,pet,grams,date", new String[]{"Кошка", "Собака", "Хомяк"});
        assertTrue(writer.toString().startsWith("\uFEFFname,pet,grams,date\r\n"));
        assertTrue(writer.toString().contains("\"'=name,\"\"x\"\"\",\"Кошка\",25,1970-01-01T00:00:00Z"));
    }

    private static Feeding feeding(long id, String name, Pet pet, long grams, long date) {
        return new Feeding(id, name, pet, BigDecimal.valueOf(grams), date);
    }
}
