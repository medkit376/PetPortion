package com.example.petportion;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.messaging.FirebaseMessaging;

import org.json.JSONException;

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class CloudSync {
    enum Mode { AUTO, LOCAL, REMOTE }
    enum Status { READY, SYNCED, CONFLICT, OFFLINE, FAILED }
    interface Listener {
        void done(Status status);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService DISK = Executors.newSingleThreadExecutor();
    private static ValueEventListener connectionListener;
    private static Runnable queued;
    private static boolean connected;
    private static boolean busy;
    private static boolean missedChange;

    private CloudSync() {}

    static void auto(Context source) {
        Context context = source.getApplicationContext();
        MAIN.post(() -> {
            if (user(context) == null) {
                return;
            }
            startConnectionWatch(context);
            if (queued != null) {
                MAIN.removeCallbacks(queued);
            }
            queued = () -> sync(context, Mode.AUTO, status -> {});
            MAIN.postDelayed(queued, 900);
        });
    }

    static void accountChanged(Context context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            return;
        }
        if (user(context) == null) {
            FirebaseMessaging.getInstance().setAutoInitEnabled(false);
            FirebaseMessaging.getInstance().deleteToken();
            FirebaseAuth.getInstance().signOut();
            return;
        }
        FirebaseMessaging.getInstance().setAutoInitEnabled(pushEnabled(context));
        auto(context);
    }

    static FirebaseUser user(Context context) {
        String activeId = AccountStore.activeId(context);
        if (!activeId.startsWith("google_")) {
            return null;
        }
        try {
            CloudConfig.initialize(context);
        } catch (IOException | JSONException | IllegalStateException error) {
            return null;
        }
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user != null && activeId.equals("google_" + user.getUid()) ? user : null;
    }

    static SharedPreferences settings(Context context, String identity) {
        return context.getSharedPreferences("cloud_" + identity, Context.MODE_PRIVATE);
    }

    static boolean pushEnabled(Context context) {
        return settings(context, AccountStore.activeId(context)).getBoolean("push", false);
    }

    private static void startConnectionWatch(Context context) {
        if (connectionListener != null) {
            return;
        }
        connectionListener = new ValueEventListener() {
            @Override public void onDataChange(DataSnapshot snapshot) {
                connected = Boolean.TRUE.equals(snapshot.getValue(Boolean.class));
                if (connected) {
                    auto(context);
                }
            }

            @Override public void onCancelled(DatabaseError error) {
                connected = false;
            }
        };
        FirebaseDatabase.getInstance().getReference(".info/connected")
                .addValueEventListener(connectionListener);
    }

    static void sync(Context source, Mode mode, Listener listener) {
        Context context = source.getApplicationContext();
        FirebaseUser user = user(context);
        if (user == null) {
            listener.done(Status.FAILED);
            return;
        }
        startConnectionWatch(context);
        if (!connected) {
            listener.done(Status.OFFLINE);
            return;
        }
        if (busy) {
            if (mode == Mode.AUTO) {
                missedChange = true;
            }
            listener.done(Status.READY);
            return;
        }
        busy = true;
        String identity = AccountStore.activeId(context);
        SharedPreferences state = settings(context, identity);
        DatabaseReference remote = FirebaseDatabase.getInstance().getReference("petportion")
                .child(user.getUid());
        DISK.execute(() -> {
            try (PortionStore store = new PortionStore(context, AccountStore.nameFor(identity))) {
                String local = CloudSnapshot.read(store.getWritableDatabase());
                String localHash = CloudSnapshot.hash(local);
                CloudSnapshot.validateSize(local);
                MAIN.post(() -> remote.get().addOnSuccessListener(snapshot ->
                        reconcile(context, identity, state, remote, snapshot, local,
                                localHash, mode, listener)).addOnFailureListener(error ->
                        finish(context, listener, Status.FAILED)));
            } catch (Exception error) {
                MAIN.post(() -> finish(context, listener, Status.FAILED));
            }
        });
    }

    private static void reconcile(Context context, String identity, SharedPreferences state,
            DatabaseReference remote, DataSnapshot snapshot, String local, String localHash,
            Mode mode, Listener listener) {
        if (!identity.equals(AccountStore.activeId(context))) {
            finish(context, listener, Status.FAILED);
            return;
        }
        String revision = snapshot.child("revision").getValue(String.class);
        String payload = snapshot.child("payload").getValue(String.class);
        if (revision == null || payload == null) {
            if (snapshot.exists() || mode == Mode.REMOTE) {
                finish(context, listener, Status.FAILED);
            } else {
                upload(context, identity, state, remote, null, local, localHash, listener);
            }
            return;
        }
        if (local.equals(payload)) {
            acknowledge(state, revision, localHash);
            finish(context, listener, Status.SYNCED);
            return;
        }
        boolean localUnchanged = localHash.equals(state.getString("localHash", ""));
        boolean remoteUnchanged = revision.equals(state.getString("revision", ""));
        try {
            if (mode == Mode.REMOTE || mode == Mode.AUTO && (localUnchanged || !state.contains("revision") && CloudSnapshot.empty(local))) {
                download(context, identity, state, revision, payload, localHash, listener);
            } else if (mode == Mode.LOCAL || mode == Mode.AUTO && remoteUnchanged) {
                upload(context, identity, state, remote, revision, local, localHash, listener);
            } else {
                finish(context, listener, Status.CONFLICT);
            }
        } catch (JSONException error) {
            finish(context, listener, Status.FAILED);
        }
    }

    private static void download(Context context, String identity, SharedPreferences state,
            String revision, String payload, String expectedHash, Listener listener) {
        DISK.execute(() -> {
            try (PortionStore store = new PortionStore(context, AccountStore.nameFor(identity))) {
                boolean applied = identity.equals(AccountStore.activeId(context))
                        && CloudSnapshot.replaceIfUnchanged(store.getWritableDatabase(), payload, expectedHash);
                if (applied) {
                    acknowledge(state, revision, CloudSnapshot.hash(payload));
                }
                MAIN.post(() -> finish(context, listener, applied ? Status.SYNCED : Status.CONFLICT));
            } catch (Exception error) {
                MAIN.post(() -> finish(context, listener, Status.FAILED));
            }
        });
    }

    private static void upload(Context context, String identity, SharedPreferences state,
            DatabaseReference remote, String revision, String local, String localHash, Listener listener) {
        String nextRevision = UUID.randomUUID().toString();
        remote.runTransaction(new Transaction.Handler() {
            @Override public Transaction.Result doTransaction(MutableData current) {
                String observed = current.child("revision").getValue(String.class);
                if (!Objects.equals(observed, revision)
                        || !identity.equals(AccountStore.activeId(context))) {
                    return Transaction.abort();
                }
                current.child("revision").setValue(nextRevision);
                current.child("payload").setValue(local);
                return Transaction.success(current);
            }

            @Override public void onComplete(DatabaseError error, boolean committed, DataSnapshot snapshot) {
                if (committed) {
                    acknowledge(state, nextRevision, localHash);
                }
                finish(context, listener, error != null ? Status.FAILED
                        : committed ? Status.SYNCED : Status.CONFLICT);
            }
        }, false);
    }

    private static void acknowledge(SharedPreferences state, String revision, String hash) {
        state.edit().putString("revision", revision).putString("localHash", hash).apply();
    }

    private static void finish(Context context, Listener listener, Status status) {
        busy = false;
        listener.done(status);
        if (missedChange) {
            missedChange = false;
            auto(context);
        }
    }
}
