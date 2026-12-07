package com.example.petportion;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.messaging.FirebaseMessaging;

import org.json.JSONException;

import java.io.IOException;

public class CloudActivity extends AppCompatActivity {
    private String clientId;
    private CancellationSignal loginRequest;
    private final ActivityResultLauncher<String> notifications = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), allowed -> {
                if (allowed) {
                    setPush(true);
                } else {
                    showMenu();
                }
            });

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            clientId = CloudConfig.initialize(this);
        } catch (IOException | JSONException | IllegalStateException error) {
            message(R.string.cloud_unconfigured, this::finish);
            return;
        }
        showMenu();
    }

    private void showMenu() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        FirebaseUser user = CloudSync.user(this);
        if (user == null) {
            new MaterialAlertDialogBuilder(this).setTitle(R.string.cloud_title)
                    .setMessage(R.string.cloud_sign_in_note)
                    .setPositiveButton(R.string.google_sign_in, (dialog, which) -> googleSignIn())
                    .setNegativeButton(R.string.cancel, (dialog, which) -> finish())
                    .setOnCancelListener(dialog -> finish()).show();
            return;
        }
        boolean push = CloudSync.pushEnabled(this);
        CharSequence[] actions = {getText(R.string.sync_now),
                getText(push ? R.string.push_disable : R.string.push_enable),
                getText(R.string.push_device_code)};
        new MaterialAlertDialogBuilder(this).setTitle(R.string.cloud_title)
                .setItems(actions, (dialog, choice) -> {
                    if (choice == 0) {
                        runSync(CloudSync.Mode.AUTO);
                    } else if (choice == 1) {
                        changePush(!push);
                    } else {
                        showDeviceToken();
                    }
                }).setNegativeButton(R.string.back, (dialog, which) -> finish())
                .setOnCancelListener(dialog -> finish()).show();
    }

    private void googleSignIn() {
        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(clientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option).build();
        loginRequest = new CancellationSignal();
        CredentialManager.create(this).getCredentialAsync(this, request, loginRequest,
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override public void onResult(GetCredentialResponse response) {
                        exchangeCredential(response.getCredential());
                    }

                    @Override public void onError(GetCredentialException error) {
                        if (!isDestroyed()) {
                            message(R.string.google_sign_in_failed, CloudActivity.this::showMenu);
                        }
                    }
                });
    }

    private void exchangeCredential(Credential credential) {
        if (!(credential instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            message(R.string.google_sign_in_failed, this::showMenu);
            return;
        }
        try {
            GoogleIdTokenCredential token = GoogleIdTokenCredential.createFrom(credential.getData());
            FirebaseAuth.getInstance()
                    .signInWithCredential(GoogleAuthProvider.getCredential(token.getIdToken(), null))
                    .addOnSuccessListener(this, result -> {
                        FirebaseUser user = result.getUser();
                        if (user == null) {
                            message(R.string.google_sign_in_failed, this::showMenu);
                            return;
                        }
                        String displayName = user.getDisplayName();
                        AccountStore.switchTo(this, "google_" + user.getUid(),
                                displayName == null || displayName.isEmpty()
                                        ? getString(R.string.google_account) : displayName);
                        startActivity(new Intent(this, MainActivity.class).addFlags(
                                Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    }).addOnFailureListener(this, error ->
                            message(R.string.google_sign_in_failed, this::showMenu));
        } catch (Exception error) {
            message(R.string.google_sign_in_failed, this::showMenu);
        }
    }

    private void runSync(CloudSync.Mode mode) {
        CloudSync.sync(this, mode, status -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (status == CloudSync.Status.CONFLICT) {
                new MaterialAlertDialogBuilder(this).setTitle(R.string.sync_conflict)
                        .setMessage(R.string.sync_conflict_help)
                        .setPositiveButton(R.string.keep_local,
                                (dialog, which) -> confirmReplacement(CloudSync.Mode.LOCAL))
                        .setNegativeButton(R.string.keep_cloud,
                                (dialog, which) -> confirmReplacement(CloudSync.Mode.REMOTE))
                        .setNeutralButton(R.string.cancel, (dialog, which) -> showMenu())
                        .setOnCancelListener(dialog -> showMenu()).show();
            } else {
                int message;
                switch (status) {
                    case SYNCED: message = R.string.sync_complete; break;
                    case OFFLINE: message = R.string.sync_offline; break;
                    case READY: message = R.string.sync_busy; break;
                    default: message = R.string.sync_failed;
                }
                message(message, this::showMenu);
            }
        });
    }

    private void confirmReplacement(CloudSync.Mode mode) {
        new MaterialAlertDialogBuilder(this).setTitle(mode == CloudSync.Mode.LOCAL
                        ? R.string.replace_cloud : R.string.replace_local)
                .setPositiveButton(R.string.replace_data, (dialog, which) -> runSync(mode))
                .setNegativeButton(R.string.cancel, (dialog, which) -> showMenu())
                .setOnCancelListener(dialog -> showMenu()).show();
    }

    private void changePush(boolean enabled) {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            setPush(enabled);
        }
    }

    private void setPush(boolean enabled) {
        CloudSync.settings(this, AccountStore.activeId(this)).edit().putBoolean("push", enabled).apply();
        FirebaseMessaging.getInstance().setAutoInitEnabled(enabled);
        if (!enabled) {
            FirebaseMessaging.getInstance().deleteToken();
        }
        showMenu();
    }

    private void showDeviceToken() {
        if (!CloudSync.pushEnabled(this)) {
            message(R.string.push_turn_on, this::showMenu);
            return;
        }
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(this, token -> {
            android.widget.TextView value = new android.widget.TextView(this);
            value.setText(token);
            value.setTextIsSelectable(true);
            int padding = Math.round(24 * getResources().getDisplayMetrics().density);
            value.setPadding(padding, padding, padding, 0);
            new MaterialAlertDialogBuilder(this).setTitle(R.string.push_device_code)
                    .setView(value).setPositiveButton(android.R.string.ok, (dialog, which) -> showMenu())
                    .setOnCancelListener(dialog -> showMenu()).show();
        }).addOnFailureListener(this, error -> {
            Toast.makeText(this, R.string.push_unavailable, Toast.LENGTH_LONG).show();
            showMenu();
        });
    }

    private void message(int message, Runnable afterward) {
        if (!isFinishing() && !isDestroyed()) {
            new MaterialAlertDialogBuilder(this).setTitle(R.string.cloud_title).setMessage(message)
                    .setPositiveButton(android.R.string.ok, (dialog, which) -> afterward.run())
                    .setOnCancelListener(dialog -> afterward.run()).show();
        }
    }

    @Override protected void onDestroy() {
        if (loginRequest != null) {
            loginRequest.cancel();
        }
        super.onDestroy();
    }
}
