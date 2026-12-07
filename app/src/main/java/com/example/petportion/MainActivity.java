package com.example.petportion;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.drawable.DrawableCompat;

import com.example.petportion.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ActivityMainBinding binding = ActivityMainBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        binding.start.setOnClickListener(view -> startActivity(new Intent(this, PetsActivity.class)));
        binding.history.setOnClickListener(view -> startActivity(new Intent(this, HistoryActivity.class)));
        binding.myPets.setOnClickListener(view -> startActivity(new Intent(this, MyPetsActivity.class)));
        binding.diary.setOnClickListener(view -> startActivity(new Intent(this, DiaryActivity.class)));
        binding.reminders.setOnClickListener(view -> startActivity(new Intent(this, ReminderActivity.class)));
        FeedingReminder.restoreIfMissing(this);
        var accountIcon = getDrawable(R.drawable.ic_avatar).mutate();
        DrawableCompat.setTint(accountIcon, getColor(R.color.primary));
        MenuItem account = binding.toolbar.getMenu().add(R.string.account).setIcon(accountIcon);
        account.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        account.setOnMenuItemClickListener(item -> {
            startActivity(new Intent(this, AccountActivity.class));
            return true;
        });

        var icon = getDrawable(R.drawable.ic_info).mutate();
        DrawableCompat.setTint(icon, getColor(R.color.primary));
        MenuItem about = binding.toolbar.getMenu().add(R.string.about).setIcon(icon);
        about.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        about.setOnMenuItemClickListener(item -> {
            startActivity(new Intent(this, AuthorActivity.class));
            return true;
        });
    }

    @Override protected void onResume() {
        super.onResume();
        CloudSync.auto(this);
    }
}
