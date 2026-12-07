package com.example.petportion;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;

import com.example.petportion.databinding.ItemPortionBinding;

import java.util.Collections;
import java.util.List;

final class SavedPetAdapter<T> extends BaseAdapter {
    interface RowFormatter<T> {
        void bind(ItemPortionBinding row, T value);
    }

    private final RowFormatter<T> formatter;
    private List<T> items = Collections.emptyList();

    SavedPetAdapter(RowFormatter<T> formatter) {
        this.formatter = formatter;
    }

    void replace(List<T> values) {
        items = values;
        notifyDataSetChanged();
    }

    @Override public int getCount() {
        return items.size();
    }

    @Override public T getItem(int position) {
        return items.get(position);
    }

    @Override public long getItemId(int position) {
        return position;
    }

    @Override public View getView(int position, View recycledView, ViewGroup parent) {
        ItemPortionBinding row = recycledView == null
                ? ItemPortionBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false)
                : ItemPortionBinding.bind(recycledView);
        formatter.bind(row, getItem(position));
        return row.getRoot();
    }
}
