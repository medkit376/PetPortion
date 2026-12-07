package com.example.petportion;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.InputType;
import android.text.method.DigitsKeyListener;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.petportion.databinding.ActivityPetListBinding;
import com.example.petportion.databinding.DialogFeedingBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

public class DiaryActivity extends AppCompatActivity {
    private ActivityPetListBinding binding;
    private PortionStore store;
    private SavedPetAdapter<Feeding> adapter;
    private Pet species;
    private DiaryEntries.Order order = DiaryEntries.Order.NEWEST;
    private List<Feeding> feedings = java.util.Collections.emptyList();

    private final ActivityResultLauncher<String> csvDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/csv"), this::writeExport);

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PortionStore(this);
        binding = ActivityPetListBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        binding.heading.setText(R.string.diary);
        binding.searchLayout.setVisibility(View.VISIBLE);
        if (state != null) {
            String filter = state.getString("species");
            species = filter == null ? null : Pet.valueOf(filter);
            order = DiaryEntries.Order.valueOf(state.getString("order", DiaryEntries.Order.NEWEST.name()));
        }
        binding.toolbar.getMenu().add(R.string.filter_species)
                .setOnMenuItemClickListener(item -> { chooseFilter(); return true; });
        binding.toolbar.getMenu().add(R.string.sort_entries)
                .setOnMenuItemClickListener(item -> { chooseOrder(); return true; });
        binding.toolbar.getMenu().add(R.string.export_diary)
                .setOnMenuItemClickListener(item -> { csvDocument.launch("PetPortion-diary.csv"); return true; });
        binding.emptyTitle.setText(R.string.diary_empty);
        binding.emptyBody.setText(R.string.diary_empty_help);
        binding.add.setText(R.string.add_feeding);
        binding.add.setOnClickListener(view -> choosePet());
        adapter = new SavedPetAdapter<>((row, feeding) -> {
            ScreenAppearance.setPetIcon(row.petIcon, feeding.pet);
            row.species.setText(feeding.petName);
            row.summary.setText(getString(R.string.feeding_summary, Portion.format(feeding.grams),
                    dateTime(feeding.timestamp)));
        });
        binding.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                renderEntries();
            }
            @Override public void afterTextChanged(Editable value) {}
        });
        binding.entries.setAdapter(adapter);
        binding.entries.setEmptyView(binding.empty);
        binding.entries.setOnItemClickListener((parent, view, position, id) ->
                editFeeding(adapter.getItem(position)));
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        feedings = store.feedings();
        Calendar today = Calendar.getInstance();
        Calendar entryDate = Calendar.getInstance();
        int count = 0;
        for (Feeding feeding : feedings) {
            entryDate.setTimeInMillis(feeding.timestamp);
            if (today.get(Calendar.YEAR) == entryDate.get(Calendar.YEAR)
                    && today.get(Calendar.DAY_OF_YEAR) == entryDate.get(Calendar.DAY_OF_YEAR)) {
                count++;
            }
        }
        binding.subtitle.setText(getResources().getQuantityString(R.plurals.today_feedings, count, count));
        renderEntries();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("species", species == null ? null : species.name());
        state.putString("order", order.name());
    }

    private void renderEntries() {
        List<Feeding> filtered = DiaryEntries.visible(feedings, binding.search.getText().toString(),
                species, order);
        binding.emptyTitle.setText(feedings.isEmpty() ? R.string.diary_empty : R.string.no_matching_entries);
        binding.emptyBody.setText(feedings.isEmpty() ? R.string.diary_empty_help : R.string.try_filter);
        binding.toolbar.setSubtitle(species == null ? null : getString(species.label));
        adapter.replace(filtered);
    }

    private void chooseFilter() {
        Pet[] pets = Pet.values();
        String[] options = new String[pets.length + 1];
        options[0] = getString(R.string.all_species);
        for (int index = 0; index < pets.length; index++) {
            options[index + 1] = getString(pets[index].label);
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.filter_species)
                .setSingleChoiceItems(options, species == null ? 0 : species.ordinal() + 1,
                        (dialog, selected) -> {
                            species = selected == 0 ? null : pets[selected - 1];
                            renderEntries();
                            dialog.dismiss();
                        }).setNegativeButton(R.string.cancel, null).show();
    }

    private void chooseOrder() {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.sort_entries)
                .setSingleChoiceItems(R.array.diary_order, order.ordinal(), (dialog, selected) -> {
                    order = DiaryEntries.Order.values()[selected];
                    renderEntries();
                    dialog.dismiss();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void writeExport(Uri uri) {
        if (uri == null) {
            return;
        }
        try (OutputStream stream = getContentResolver().openOutputStream(uri, "wt")) {
            if (stream == null) {
                throw new IOException("Unable to open export document");
            }
            OutputStreamWriter writer = new OutputStreamWriter(stream, StandardCharsets.UTF_8);
            Pet[] pets = Pet.values();
            String[] labels = new String[pets.length];
            for (int index = 0; index < pets.length; index++) {
                labels[index] = getString(pets[index].label);
            }
            DiaryEntries.export(writer, store.feedings(), getString(R.string.csv_header), labels);
            writer.flush();
            Toast.makeText(this, R.string.export_ok, Toast.LENGTH_SHORT).show();
        } catch (IOException | SecurityException error) {
            Toast.makeText(this, R.string.export_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void choosePet() {
        List<PetProfile> profiles = store.profiles();
        if (profiles.isEmpty()) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.no_profile_for_feeding)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.my_pets, (dialog, which) ->
                            startActivity(new Intent(this, MyPetsActivity.class)))
                    .show();
            return;
        }
        String[] labels = new String[profiles.size()];
        for (int index = 0; index < profiles.size(); index++) {
            PetProfile profile = profiles.get(index);
            labels[index] = getString(R.string.feeding_pet_option, profile.name,
                    getString(profile.pet.label));
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.choose_feeding_pet)
                .setItems(labels, (dialog, which) -> {
                    PetProfile profile = profiles.get(which);
                    editFeeding(new Feeding(0, profile.name, profile.pet, null, System.currentTimeMillis()));
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void editFeeding(Feeding feeding) {
        DialogFeedingBinding fields = DialogFeedingBinding.inflate(LayoutInflater.from(this));
        fields.grams.setKeyListener(DigitsKeyListener.getInstance("0123456789.,"));
        fields.grams.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (feeding.grams != null) {
            fields.grams.setText(Portion.format(feeding.grams));
        }

        Calendar date = Calendar.getInstance();
        date.setTimeInMillis(feeding.timestamp);
        fields.dateTime.setText(dateTime(feeding.timestamp));
        fields.dateTime.setOnClickListener(view -> chooseDateTime(fields, date));

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.feeding_dialog_title, feeding.petName))
                .setView(fields.getRoot())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save_item, null);
        if (feeding.id != 0) {
            builder.setNeutralButton(R.string.delete_feeding, (dialog, which) -> confirmDelete(feeding.id));
        }
        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            BigDecimal grams = Portion.parseWeight(fields.grams.getText().toString());
            if (grams == null) {
                fields.gramsLayout.setError(getString(R.string.invalid_grams));
                return;
            }
            if (date.getTimeInMillis() > System.currentTimeMillis()) {
                fields.dateTime.setError(getString(R.string.feeding_in_future));
                return;
            }
            store.saveFeeding(new Feeding(feeding.id, feeding.petName, feeding.pet, grams,
                    date.getTimeInMillis()));
            dialog.dismiss();
            refresh();
        });
    }

    private void chooseDateTime(DialogFeedingBinding fields, Calendar date) {
        DatePickerDialog datePicker = new DatePickerDialog(this, (view, year, month, day) ->
                new TimePickerDialog(this, (clock, hour, minute) -> {
                    date.set(year, month, day, hour, minute, 0);
                    date.set(Calendar.MILLISECOND, 0);
                    fields.dateTime.setError(null);
                    fields.dateTime.setText(dateTime(date.getTimeInMillis()));
                }, date.get(Calendar.HOUR_OF_DAY), date.get(Calendar.MINUTE),
                        android.text.format.DateFormat.is24HourFormat(this)).show(),
                date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH));
        datePicker.getDatePicker().setMaxDate(System.currentTimeMillis());
        datePicker.show();
    }

    private void confirmDelete(long id) {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.delete_feeding_question)
                .setPositiveButton(R.string.delete_feeding, (dialog, which) -> {
                    store.deleteFeeding(id);
                    refresh();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private static String dateTime(long timestamp) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(timestamp));
    }

    @Override protected void onDestroy() {
        store.close();
        super.onDestroy();
    }
}
