package com.example.petportion;

import android.content.Intent;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petportion.databinding.ActivityResultBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.math.BigDecimal;

public class ResultActivity extends AppCompatActivity {
    private ActivityResultBinding binding;
    private PortionStore store;
    private long recordId;
    private Portion portion;

    private final ActivityResultLauncher<Intent> editWeight = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                    return;
                }
                BigDecimal weight = Portion.parseWeight(result.getData().getStringExtra(Portion.WEIGHT));
                if (weight != null && store.updateWeight(recordId, weight)) {
                    portion = store.find(recordId);
                    render();
                }
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PortionStore(this);
        recordId = state == null ? getIntent().getLongExtra(Portion.ID, 0)
                : state.getLong(Portion.ID);
        portion = recordId == 0 ? Portion.from(getIntent()) : store.find(recordId);
        if (portion == null) {
            finish();
            return;
        }

        binding = ActivityResultBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        binding.save.setOnClickListener(view -> {
            recordId = store.add(portion);
            render();
        });
        binding.edit.setOnClickListener(view -> editWeight.launch(
                portion.writeTo(new Intent(this, WeightActivity.class))));
        binding.delete.setOnClickListener(view -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_question)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    store.delete(recordId);
                    finish();
                }).show());
        render();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putLong(Portion.ID, recordId);
    }

    @Override protected void onDestroy() {
        if (store != null) {
            store.close();
        }
        super.onDestroy();
    }

    private void render() {
        Pet pet = portion.pet;
        int accent = getColor(pet.accent);
        ScreenAppearance.setPetIcon(binding.petIcon, pet);
        binding.portionCard.setCardBackgroundColor(getColor(pet.surface));
        binding.portionLabel.setTextColor(accent);
        binding.grams.setTextColor(accent);
        String grams = portion.displayGrams();
        SpannableString amount = new SpannableString(getString(R.string.amount, grams));
        amount.setSpan(new RelativeSizeSpan(0.42f), grams.length(), amount.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        binding.grams.setText(amount);
        binding.tip.setText(pet.tip);
        binding.petName.setText(pet.label);
        binding.breed.setText(getString(R.string.profile_breed, portion.breed));
        binding.brand.setText(getString(R.string.profile_brand, portion.brand));
        binding.weight.setText(getString(R.string.weight_summary, portion.displayWeight()));
        boolean saved = recordId != 0;
        binding.save.setVisibility(saved ? View.GONE : View.VISIBLE);
        binding.edit.setVisibility(saved ? View.VISIBLE : View.GONE);
        binding.delete.setVisibility(saved ? View.VISIBLE : View.GONE);
        binding.toolbar.setSubtitle(saved ? getString(R.string.saved) : null);
    }
}
