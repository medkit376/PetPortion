package com.example.petportion;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petportion.databinding.ActivityPetsBinding;

public class PetsActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ActivityPetsBinding binding = ActivityPetsBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        binding.cat.setOnClickListener(view -> select(Pet.CAT));
        binding.dog.setOnClickListener(view -> select(Pet.DOG));
        binding.hamster.setOnClickListener(view -> select(Pet.HAMSTER));
    }

    private void select(Pet pet) {
        boolean createProfile = getIntent().getBooleanExtra(PetProfile.CREATE, false);
        startActivity(new Intent(this, ProfileActivity.class).putExtra(Pet.EXTRA, pet.name())
                .putExtra(PetProfile.CREATE, createProfile));
        if (createProfile) {
            finish();
        }
    }
}
