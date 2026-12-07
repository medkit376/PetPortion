package com.example.petportion;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONException;
import org.json.JSONObject;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class AccountStore {
    private static final String GUEST = "guest";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SharedPreferences accounts;

    AccountStore(Context context) {
        accounts = context.getSharedPreferences("local_accounts", Context.MODE_PRIVATE);
    }

    private static SharedPreferences session(Context context) {
        return context.getSharedPreferences("account_session", Context.MODE_PRIVATE);
    }

    static String activeId(Context context) {
        return session(context).getString("id", GUEST);
    }

    static String activeName(Context context) {
        return session(context).getString("name", "");
    }

    static String databaseName(Context context) {
        return nameFor(activeId(context));
    }

    static String nameFor(String id) {
        return GUEST.equals(id) ? "portions.db" : "portions-" + id + ".db";
    }

    static void switchTo(Context context, String id, String name) {
        session(context).edit().putString("id", id).putString("name", name).apply();
        FeedingReminder.schedule(context);
        CloudSync.accountChanged(context);
    }

    static void enterGuest(Context context) {
        switchTo(context, GUEST, "");
    }

    static String normalizeLogin(String login) {
        return login.trim().toLowerCase(Locale.ROOT);
    }

    static boolean validLogin(String login) {
        return login.matches("[a-z0-9._-]{3,30}");
    }

    static boolean validPassword(char[] password) {
        return password.length >= 8 && password.length <= 128;
    }

    synchronized Registration register(String login, char[] password)
            throws JSONException, GeneralSecurityException {
        if (accounts.contains(login)) {
            return null;
        }
        String id = UUID.randomUUID().toString();
        String code = newRecoveryCode();
        save(login, id, password, code);
        return new Registration(id, code);
    }

    String signIn(String login, char[] password) throws JSONException, GeneralSecurityException {
        JSONObject account = read(login);
        if (account == null) {
            return null;
        }
        byte[] expected = decode(account.getString("passwordHash"));
        byte[] actual = hashPassword(password, decode(account.getString("salt")));
        boolean matches = MessageDigest.isEqual(expected, actual);
        Arrays.fill(actual, (byte) 0);
        return matches ? account.getString("id") : null;
    }

    synchronized Registration reset(String login, String code, char[] password)
            throws JSONException, GeneralSecurityException {
        JSONObject account = read(login);
        if (account == null || !MessageDigest.isEqual(decode(account.getString("recoveryHash")),
                recoveryHash(code.trim()))) {
            return null;
        }
        String id = account.getString("id");
        String nextCode = newRecoveryCode();
        save(login, id, password, nextCode);
        return new Registration(id, nextCode);
    }

    private JSONObject read(String login) throws JSONException {
        String value = accounts.getString(login, null);
        return value == null ? null : new JSONObject(value);
    }

    private void save(String login, String id, char[] password, String code)
            throws GeneralSecurityException, JSONException {
        byte[] salt = randomBytes(16);
        byte[] hash = hashPassword(password, salt);
        JSONObject account = new JSONObject().put("id", id)
                .put("salt", encode(salt)).put("passwordHash", encode(hash))
                .put("recoveryHash", encode(recoveryHash(code)));
        if (!accounts.edit().putString(login, account.toString()).commit()) {
            throw new IllegalStateException("Unable to save the local account");
        }
        Arrays.fill(hash, (byte) 0);
    }

    private static String newRecoveryCode() {
        return Base64.encodeToString(randomBytes(18),
                Base64.NO_WRAP | Base64.NO_PADDING | Base64.URL_SAFE);
    }

    private static byte[] recoveryHash(String code) throws GeneralSecurityException {
        return MessageDigest.getInstance("SHA-256")
                .digest(code.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static byte[] hashPassword(char[] password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, 600_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    private static byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        RANDOM.nextBytes(bytes);
        return bytes;
    }

    private static String encode(byte[] bytes) {
        return Base64.encodeToString(bytes, Base64.NO_WRAP);
    }

    private static byte[] decode(String value) {
        return Base64.decode(value, Base64.NO_WRAP);
    }

    static final class Registration {
        final String id;
        final String recoveryCode;

        Registration(String id, String recoveryCode) {
            this.id = id;
            this.recoveryCode = recoveryCode;
        }
    }
}
