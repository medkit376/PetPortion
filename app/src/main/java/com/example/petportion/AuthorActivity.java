package com.example.petportion;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petportion.databinding.ActivityAuthorBinding;

public class AuthorActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ActivityAuthorBinding binding = ActivityAuthorBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        binding.back.setOnClickListener(view -> finish());
    }
}
