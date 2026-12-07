package com.example.petportion;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.FileProvider;

import androidx.appcompat.app.AppCompatActivity;

import com.example.petportion.databinding.ActivityProfileBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.io.File;
import java.io.IOException;

public class ProfileActivity extends AppCompatActivity {
    private PortionStore store;
    private ActivityProfileBinding binding;
    private Pet pet;
    private byte[] photo;
    private String cameraFile;

    private final ActivityResultLauncher<PickVisualMediaRequest> gallery = registerForActivityResult(
            new ActivityResultContracts.PickVisualMedia(), this::acceptPhoto);
    private final ActivityResultLauncher<Uri> camera = registerForActivityResult(
            new ActivityResultContracts.TakePicture() {
                @Override public Intent createIntent(Context context, Uri uri) {
                    Intent intent = super.createIntent(context, uri);
                    intent.setClipData(ClipData.newRawUri("pet photo", uri));
                    return intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                }
            }, success -> {
                if (cameraFile != null) {
                    File file = new File(cameraFile);
                    if (success) {
                        acceptPhoto(photoUri(file));
                    }
                    file.delete();
                    cameraFile = null;
                }
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        long profileId = getIntent().getLongExtra(PetProfile.ID, 0);
        boolean creating = getIntent().getBooleanExtra(PetProfile.CREATE, false);
        store = new PortionStore(this);
        PetProfile profile = profileId == 0 ? null : store.profile(profileId);
        pet = profileId == 0 ? Pet.from(getIntent()) : profile == null ? null : profile.pet;
        if (pet == null) {
            finish();
            return;
        }

        binding = ActivityProfileBinding.inflate(getLayoutInflater());
        if (state != null) {
            cameraFile = state.getString("cameraFile");
            photo = state.getByteArray("photo");
        } else if (profile != null) {
            photo = profile.photo;
        }
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        renderPhoto();
        binding.petName.setText(pet.label);
        prepareOptions(binding.breed, R.string.unspecified_breed, pet.breeds,
                profile == null ? null : profile.breed);
        prepareOptions(binding.brand, R.string.unspecified_brand, pet.brands,
                profile == null ? null : profile.brand);

        binding.next.setOnClickListener(view -> startActivity(new Intent(this, WeightActivity.class)
                .putExtra(Pet.EXTRA, pet.name())
                .putExtra(Portion.BREED, binding.breed.getText().toString())
                .putExtra(Portion.BRAND, binding.brand.getText().toString())));

        if (creating || profile != null) {
            binding.profileHelp.setText(R.string.saved_profile_help);
            binding.nameLayout.setVisibility(View.VISIBLE);
            binding.editPhoto.setVisibility(View.VISIBLE);
            binding.editPhoto.setOnClickListener(view -> choosePhoto());
            binding.saveProfile.setVisibility(View.VISIBLE);
            binding.saveProfile.setOnClickListener(view -> {
                String name = binding.name.getText().toString().trim();
                if (name.isEmpty()) {
                    binding.nameLayout.setError(getString(R.string.name_required));
                    return;
                }
                store.saveProfile(new PetProfile(profileId, name, pet,
                        binding.breed.getText().toString(), binding.brand.getText().toString(), photo));
                finish();
            });
            binding.next.setVisibility(creating ? View.GONE : View.VISIBLE);
            binding.next.setText(R.string.calculate);
        }
        if (profile != null) {
            binding.name.setText(profile.name);
            binding.deleteProfile.setVisibility(View.VISIBLE);
            binding.deleteProfile.setOnClickListener(view -> new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.delete_profile_question)
                    .setMessage(R.string.delete_profile_note)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.delete_profile, (dialog, which) -> {
                        store.deleteProfile(profileId);
                        finish();
                    }).show());
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("cameraFile", cameraFile);
        state.putByteArray("photo", photo);
    }

    private void choosePhoto() {
        int[] options = photo == null
                ? new int[]{R.string.choose_gallery, R.string.take_photo}
                : new int[]{R.string.choose_gallery, R.string.take_photo, R.string.remove_photo};
        CharSequence[] labels = new CharSequence[options.length];
        for (int index = 0; index < options.length; index++) {
            labels[index] = getText(options[index]);
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.edit_pet_photo)
                .setItems(labels, (dialog, selected) -> {
                    if (selected == 0) {
                        gallery.launch(new PickVisualMediaRequest.Builder()
                                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                                .build());
                    } else if (selected == 1) {
                        takePhoto();
                    } else {
                        photo = null;
                        renderPhoto();
                    }
                }).show();
    }

    private void takePhoto() {
        File directory = new File(getCacheDir(), "camera");
        File file = null;
        try {
            if (!directory.isDirectory() && !directory.mkdirs()) {
                throw new IOException("Unable to create camera cache");
            }
            file = File.createTempFile("photo-", ".jpg", directory);
            cameraFile = file.getAbsolutePath();
            camera.launch(photoUri(file));
        } catch (IOException | ActivityNotFoundException | SecurityException error) {
            if (file != null) {
                file.delete();
            }
            cameraFile = null;
            Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_LONG).show();
        }
    }

    private Uri photoUri(File file) {
        return FileProvider.getUriForFile(this, getPackageName() + ".photos", file);
    }

    private void acceptPhoto(Uri uri) {
        if (uri == null) {
            return;
        }
        try {
            photo = PetPhotos.read(getContentResolver(), uri);
            renderPhoto();
        } catch (IOException | SecurityException error) {
            Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void renderPhoto() {
        if (photo == null) {
            binding.petIcon.setPaddingRelative(dp(16), dp(16), dp(16), dp(16));
            ScreenAppearance.setPetIcon(binding.petIcon, pet);
        } else {
            binding.petIcon.setPaddingRelative(0, 0, 0, 0);
            binding.petIcon.setImageTintList(null);
            binding.petIcon.setClipToOutline(true);
            binding.petIcon.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            binding.petIcon.setImageBitmap(BitmapFactory.decodeByteArray(photo, 0, photo.length));
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void prepareOptions(MaterialAutoCompleteTextView field, int unspecified, int options,
            String selected) {
        String[] available = getResources().getStringArray(options);
        String[] items = new String[available.length + 1];
        items[0] = getString(unspecified);
        System.arraycopy(available, 0, items, 1, available.length);
        field.setSimpleItems(items);
        field.setText(selected == null ? items[0] : selected, false);
    }

    @Override protected void onDestroy() {
        store.close();
        super.onDestroy();
    }
}
