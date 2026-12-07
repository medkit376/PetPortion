package com.example.petportion;

import org.junit.Test;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PortionTest {
    @Test public void acceptsCommaAndPointForPositiveWeights() {
        assertEquals(new BigDecimal("4.5"), Portion.parseWeight("4,5"));
        assertEquals(new BigDecimal("0.1"), Portion.parseWeight(".1"));
        assertEquals(new BigDecimal("10"), Portion.parseWeight(" 10 "));
    }

    @Test public void rejectsMissingZeroNegativeAndMalformedWeights() {
        for (String invalid : new String[]{null, "", "-", "0,0", "-1", "1.2.3", "2e8"}) {
            assertNull(Portion.parseWeight(invalid));
        }
    }

    @Test public void calculatesPortionForEachSpecies() {
        assertEquals("67,5", portion(Pet.CAT, "4.5").displayGrams());
        assertEquals("200", portion(Pet.DOG, "10").displayGrams());
        assertEquals("10", portion(Pet.HAMSTER, "0.1").displayGrams());
    }

    private static Portion portion(Pet pet, String weight) {
        return new Portion(pet, "", "", new BigDecimal(weight));
    }
}
