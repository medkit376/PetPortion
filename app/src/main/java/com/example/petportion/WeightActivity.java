package com.example.petportion;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import android.text.method.DigitsKeyListener;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petportion.databinding.ActivityWeightBinding;

import java.math.BigDecimal;

public class WeightActivity extends AppCompatActivity {
    private ActivityWeightBinding binding;
    private Pet pet;
    private boolean editing;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        pet = Pet.from(getIntent());
        if (pet == null) {
            finish();
            return;
        }
        editing = getIntent().hasExtra(Portion.WEIGHT);
        binding = ActivityWeightBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        ScreenAppearance.setPetIcon(binding.petIcon, pet);
        binding.weight.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        binding.weight.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (editing) {
            binding.toolbar.setTitle(R.string.edit);
            binding.calculate.setText(R.string.update);
            binding.weight.setText(getIntent().getStringExtra(Portion.WEIGHT).replace('.', ','));
        }
        binding.calculate.setOnClickListener(view -> submit());
        binding.weight.setOnEditorActionListener((view, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        binding.weight.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                binding.weightLayout.setError(null);
            }
            @Override public void afterTextChanged(Editable value) {}
        });
    }

    private void submit() {
        BigDecimal weight = Portion.parseWeight(binding.weight.getText().toString());
        if (weight == null) {
            binding.weightLayout.setError(getString(R.string.invalid));
            return;
        }

        getSystemService(InputMethodManager.class)
                .hideSoftInputFromWindow(binding.weight.getWindowToken(), 0);
        if (editing) {
            setResult(RESULT_OK, new Intent().putExtra(Portion.WEIGHT, weight.toPlainString()));
            finish();
            return;
        }

        Portion portion = new Portion(pet, getIntent().getStringExtra(Portion.BREED),
                getIntent().getStringExtra(Portion.BRAND), weight);
        startActivity(portion.writeTo(new Intent(this, ResultActivity.class)));
    }
}
