package com.example.petportion;

import android.content.Intent;

enum Pet {
    CAT(R.string.cat, R.drawable.ic_cat, R.color.cat, R.color.cat_soft,
            R.array.cat_breeds, R.array.cat_dog_brands, R.string.cat_tip, 15),
    DOG(R.string.dog, R.drawable.ic_dog, R.color.dog, R.color.dog_soft,
            R.array.dog_breeds, R.array.cat_dog_brands, R.string.dog_tip, 20),
    HAMSTER(R.string.hamster, R.drawable.ic_hamster, R.color.hamster, R.color.hamster_soft,
            R.array.hamster_breeds, R.array.hamster_brands, R.string.hamster_tip, 100);

    static final String EXTRA = "pet";
    final int label, icon, accent, surface, breeds, brands, tip, rate;

    Pet(int label, int icon, int accent, int surface, int breeds, int brands, int tip, int rate) {
        this.label = label;
        this.icon = icon;
        this.accent = accent;
        this.surface = surface;
        this.breeds = breeds;
        this.brands = brands;
        this.tip = tip;
        this.rate = rate;
    }

    static Pet from(Intent intent) {
        String name = intent.getStringExtra(EXTRA);
        return name == null ? null : valueOf(name);
    }
}
