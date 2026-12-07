package com.example.petportion;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;
import android.widget.ImageView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;

final class ScreenAppearance {
    private ScreenAppearance() {}

    static void setUp(AppCompatActivity activity, View root, MaterialToolbar toolbar) {
        activity.setContentView(root);
        EdgeToEdge.enable(activity, SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, keyboard));
            return insets;
        });
        if (toolbar.getNavigationIcon() != null) {
            toolbar.setNavigationOnClickListener(view -> activity.getOnBackPressedDispatcher().onBackPressed());
        }
    }

    static void setPetIcon(ImageView icon, Pet pet) {
        icon.setImageResource(pet.icon);
        icon.setImageTintList(ColorStateList.valueOf(icon.getContext().getColor(pet.accent)));
        icon.setBackgroundTintList(ColorStateList.valueOf(icon.getContext().getColor(pet.surface)));
    }
}
