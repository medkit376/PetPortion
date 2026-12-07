package com.example.petportion;

import android.content.Intent;

import java.math.BigDecimal;

final class Portion {
    static final String BREED = "breed";
    static final String BRAND = "brand";
    static final String WEIGHT = "weight";
    static final String ID = "portionId";

    final Pet pet;
    final String breed;
    final String brand;
    final BigDecimal weight;

    Portion(Pet pet, String breed, String brand, BigDecimal weight) {
        this.pet = pet;
        this.breed = breed;
        this.brand = brand;
        this.weight = weight;
    }

    static BigDecimal parseWeight(String value) {
        if (value == null || !value.trim().matches("([0-9]+([.,][0-9]*)?|[.,][0-9]+)")) {
            return null;
        }
        BigDecimal weight = new BigDecimal(value.trim().replace(',', '.'));
        return weight.signum() > 0 ? weight : null;
    }

    static Portion from(Intent intent) {
        Pet pet = Pet.from(intent);
        BigDecimal weight = parseWeight(intent.getStringExtra(WEIGHT));
        String breed = intent.getStringExtra(BREED);
        String brand = intent.getStringExtra(BRAND);
        return pet == null || weight == null || breed == null || brand == null
                ? null : new Portion(pet, breed, brand, weight);
    }

    Intent writeTo(Intent intent) {
        return intent.putExtra(Pet.EXTRA, pet.name()).putExtra(BREED, breed)
                .putExtra(BRAND, brand).putExtra(WEIGHT, weight.toPlainString());
    }

    String displayWeight() {
        return format(weight);
    }

    String displayGrams() {
        return format(weight.multiply(BigDecimal.valueOf(pet.rate)));
    }

    static String format(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
