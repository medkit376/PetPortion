package com.example.petportion;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petportion.databinding.ActivityHistoryBinding;
import com.example.petportion.databinding.ItemPortionBinding;

import java.util.Collections;
import java.util.List;

public class HistoryActivity extends AppCompatActivity {
    private ActivityHistoryBinding binding;
    private PortionStore store;
    private final HistoryAdapter adapter = new HistoryAdapter();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PortionStore(this);
        binding = ActivityHistoryBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        binding.entries.setAdapter(adapter);
        binding.entries.setEmptyView(binding.empty);
        binding.entries.setOnItemClickListener((parent, view, position, id) ->
                startActivity(new Intent(this, ResultActivity.class).putExtra(Portion.ID, id)));
    }

    @Override protected void onResume() {
        super.onResume();
        adapter.entries = store.list();
        adapter.notifyDataSetChanged();
        binding.instructions.setVisibility(adapter.entries.isEmpty() ? View.GONE : View.VISIBLE);
    }

    @Override protected void onDestroy() {
        store.close();
        super.onDestroy();
    }

    private final class HistoryAdapter extends BaseAdapter {
        private List<PortionStore.Entry> entries = Collections.emptyList();

        @Override public int getCount() {
            return entries.size();
        }

        @Override public PortionStore.Entry getItem(int position) {
            return entries.get(position);
        }

        @Override public long getItemId(int position) {
            return getItem(position).id;
        }

        @Override public boolean hasStableIds() {
            return true;
        }

        @Override public View getView(int position, View recycledView, ViewGroup parent) {
            ItemPortionBinding row = recycledView == null
                    ? ItemPortionBinding.inflate(getLayoutInflater(), parent, false)
                    : ItemPortionBinding.bind(recycledView);
            Portion portion = getItem(position).portion;
            ScreenAppearance.setPetIcon(row.petIcon, portion.pet);
            row.species.setText(portion.pet.label);
            row.summary.setText(getString(R.string.record_caption, portion.breed,
                    portion.displayWeight(), portion.displayGrams()));
            return row.getRoot();
        }
    }
}
