package com.example.petportion;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class CloudConfig {
    private static String clientId;

    private CloudConfig() {}

    static synchronized String initialize(Context context) throws IOException, JSONException {
        if (clientId != null) {
            return clientId;
        }
        JSONObject config;
        try (InputStream input = context.getAssets().open("google-services.json")) {
            ByteArrayOutputStream contents = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                contents.write(buffer, 0, count);
            }
            config = new JSONObject(new String(contents.toByteArray(), StandardCharsets.UTF_8));
        }
        JSONObject project = config.getJSONObject("project_info");
        JSONArray clients = config.getJSONArray("client");
        for (int index = 0; index < clients.length(); index++) {
            JSONObject client = clients.getJSONObject(index);
            JSONObject info = client.getJSONObject("client_info");
            if (!info.getJSONObject("android_client_info").getString("package_name")
                    .equals(context.getPackageName())) {
                continue;
            }

            JSONArray oauth = client.getJSONArray("oauth_client");
            for (int option = 0; option < oauth.length(); option++) {
                JSONObject registration = oauth.getJSONObject(option);
                if (registration.getInt("client_type") != 3) {
                    continue;
                }
                FirebaseOptions options = new FirebaseOptions.Builder()
                        .setApplicationId(info.getString("mobilesdk_app_id"))
                        .setProjectId(project.getString("project_id"))
                        .setDatabaseUrl(project.getString("firebase_url"))
                        .setGcmSenderId(project.getString("project_number"))
                        .setApiKey(client.getJSONArray("api_key").getJSONObject(0)
                                .getString("current_key"))
                        .build();
                if (FirebaseApp.getApps(context).isEmpty()) {
                    FirebaseApp.initializeApp(context, options);
                }
                clientId = registration.getString("client_id");
                return clientId;
            }
        }
        throw new JSONException("No Google OAuth web client was found");
    }
}
