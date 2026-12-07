package com.example.petportion;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petportion.databinding.ActivityPetListBinding;

public class MyPetsActivity extends AppCompatActivity {
    private PortionStore store;
    private SavedPetAdapter<PetProfile> adapter;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PortionStore(this);
        ActivityPetListBinding binding = ActivityPetListBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        binding.heading.setText(R.string.my_pets);
        binding.subtitle.setText(R.string.my_pets_help);
        binding.emptyTitle.setText(R.string.my_pets_empty);
        binding.emptyBody.setText(R.string.my_pets_empty_help);
        binding.add.setText(R.string.add_pet);
        binding.add.setOnClickListener(view -> startActivity(new Intent(this, PetsActivity.class)
                .putExtra(PetProfile.CREATE, true)));
        adapter = new SavedPetAdapter<>((row, profile) -> {
            ScreenAppearance.setPetIcon(row.petIcon, profile.pet);
            row.species.setText(profile.name);
            row.summary.setText(getString(R.string.pet_summary, getString(profile.pet.label),
                    profile.breed, profile.brand));
        });
        binding.entries.setAdapter(adapter);
        binding.entries.setEmptyView(binding.empty);
        binding.entries.setOnItemClickListener((parent, view, position, id) ->
                startActivity(new Intent(this, ProfileActivity.class)
                        .putExtra(PetProfile.ID, adapter.getItem(position).id)));
    }

    @Override protected void onResume() {
        super.onResume();
        adapter.replace(store.profiles());
    }

    @Override protected void onDestroy() {
        store.close();
        super.onDestroy();
    }
}
