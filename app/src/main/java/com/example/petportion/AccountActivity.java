package com.example.petportion;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.example.petportion.databinding.ActivityAccountBinding;
import com.example.petportion.databinding.DialogAccountBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONException;

import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AccountActivity extends AppCompatActivity {
    private enum Form {
        LOGIN(R.string.sign_in), REGISTER(R.string.register), RESET(R.string.forgot_password);

        final int title;

        Form(int title) {
            this.title = title;
        }
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private ActivityAccountBinding binding;
    private AccountStore accounts;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityAccountBinding.inflate(getLayoutInflater());
        ScreenAppearance.setUp(this, binding.getRoot(), binding.toolbar);
        accounts = new AccountStore(this);
        String username = AccountStore.activeName(this);
        boolean guest = username.isEmpty();
        binding.accountState.setText(guest ? getString(R.string.guest_state)
                : getString(R.string.signed_in_state, username));
        binding.guest.setText(guest ? R.string.continue_guest : R.string.switch_guest);
        binding.guest.setOnClickListener(view -> {
            AccountStore.enterGuest(this);
            openMain();
        });
        binding.signIn.setOnClickListener(view -> showForm(Form.LOGIN));
        binding.register.setOnClickListener(view -> showForm(Form.REGISTER));
        binding.reset.setOnClickListener(view -> showForm(Form.RESET));
        binding.cloud.setOnClickListener(view -> startActivity(new Intent(this, CloudActivity.class)));
        binding.appearance.setOnClickListener(view -> showThemes());
    }

    private void showForm(Form form) {
        DialogAccountBinding fields = DialogAccountBinding.inflate(getLayoutInflater());
        fields.recoveryLayout.setVisibility(form == Form.RESET ? View.VISIBLE : View.GONE);
        if (form == Form.RESET) {
            fields.passwordLayout.setHint(getString(R.string.account_new_password));
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(form.title)
                .setView(fields.getRoot()).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.next, null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String login = AccountStore.normalizeLogin(fields.login.getText().toString());
            char[] password = new char[fields.password.length()];
            TextUtils.getChars(fields.password.getText(), 0, password.length, password, 0);
            String code = fields.recovery.getText().toString().trim();
            fields.loginLayout.setError(null);
            fields.passwordLayout.setError(null);
            fields.recoveryLayout.setError(null);
            if (!AccountStore.validLogin(login)) {
                fields.loginLayout.setError(getString(R.string.account_invalid_login));
            } else if (!AccountStore.validPassword(password)) {
                fields.passwordLayout.setError(getString(R.string.account_invalid_password));
            } else if (form == Form.RESET && code.isEmpty()) {
                fields.recoveryLayout.setError(getString(R.string.recovery_required));
            } else {
                processAccount(form, login, password, code, dialog, fields);
                return;
            }
            Arrays.fill(password, '\0');
        });
    }

    private void processAccount(Form form, String login, char[] password, String code,
            AlertDialog dialog, DialogAccountBinding fields) {
        dialog.setCancelable(false);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        worker.execute(() -> {
            try {
                String id = null;
                AccountStore.Registration registration = null;
                if (form == Form.LOGIN) {
                    id = accounts.signIn(login, password);
                } else {
                    registration = form == Form.REGISTER ? accounts.register(login, password)
                            : accounts.reset(login, code, password);
                }
                String matchedId = id;
                AccountStore.Registration completed = registration;
                runOnUiThread(() -> finishAccount(form, login, matchedId, completed, dialog, fields));
            } catch (JSONException | GeneralSecurityException | IllegalStateException error) {
                runOnUiThread(() -> {
                    if (!isDestroyed()) {
                        unlock(dialog);
                        Toast.makeText(this, R.string.account_error, Toast.LENGTH_LONG).show();
                    }
                });
            } finally {
                Arrays.fill(password, '\0');
            }
        });
    }

    private void finishAccount(Form form, String login, String id,
            AccountStore.Registration registration, AlertDialog dialog, DialogAccountBinding fields) {
        if (isDestroyed()) {
            return;
        }
        if (id == null && registration == null) {
            unlock(dialog);
            if (form == Form.REGISTER) {
                fields.loginLayout.setError(getString(R.string.account_exists));
            } else if (form == Form.RESET) {
                fields.recoveryLayout.setError(getString(R.string.invalid_recovery));
            } else {
                fields.passwordLayout.setError(getString(R.string.invalid_credentials));
            }
            return;
        }
        fields.password.setText(null);
        fields.recovery.setText(null);
        dialog.dismiss();
        if (registration == null) {
            enterAccount(login, id);
            return;
        }

        new MaterialAlertDialogBuilder(this).setTitle(R.string.account_recovery_code)
                .setMessage(getString(R.string.new_recovery_message, registration.recoveryCode))
                .setCancelable(false)
                .setPositiveButton(R.string.next,
                        (codeDialog, which) -> enterAccount(login, registration.id))
                .show();
    }

    private static void unlock(AlertDialog dialog) {
        dialog.setCancelable(true);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
    }

    private void enterAccount(String name, String id) {
        AccountStore.switchTo(this, id, name);
        openMain();
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    private void showThemes() {
        int[] modes = {AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
                AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES};
        int selected = 0;
        for (int index = 0; index < modes.length; index++) {
            if (modes[index] == PetPortionApplication.nightMode(this)) {
                selected = index;
            }
        }
        new MaterialAlertDialogBuilder(this).setTitle(R.string.appearance)
                .setSingleChoiceItems(R.array.appearance_modes, selected, (dialog, index) -> {
                    dialog.dismiss();
                    PetPortionApplication.setNightMode(this, modes[index]);
                }).setNegativeButton(R.string.cancel, null).show();
    }

    @Override protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}
