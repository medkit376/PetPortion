package com.example.petportion;

import java.math.BigDecimal;

final class Feeding {
    final long id;
    final String petName;
    final Pet pet;
    final BigDecimal grams;
    final long timestamp;

    Feeding(long id, String petName, Pet pet, BigDecimal grams, long timestamp) {
        this.id = id;
        this.petName = petName;
        this.pet = pet;
        this.grams = grams;
        this.timestamp = timestamp;
    }
}
