package com.proy.kchada.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class SessionManager {

    private static final String PREFS = "kchada_session";
    private static final String KEY_ALIAS = "kchada_jwt_key";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {

        preferences = context.getApplicationContext()
                .getSharedPreferences(
                        PREFS,
                        Context.MODE_PRIVATE
                );
    }

    public void saveSession(
            String token,
            long expiresIn,
            String fullName) {

        try {

            Cipher cipher = Cipher.getInstance(
                    "AES/GCM/NoPadding"
            );

            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    getOrCreateKey()
            );

            byte[] encrypted = cipher.doFinal(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            long expiresAt =
                    System.currentTimeMillis()
                            + expiresIn * 1000L;

            preferences.edit()
                    .putString(
                            "token",
                            Base64.encodeToString(
                                    encrypted,
                                    Base64.NO_WRAP
                            )
                    )
                    .putString(
                            "iv",
                            Base64.encodeToString(
                                    cipher.getIV(),
                                    Base64.NO_WRAP
                            )
                    )
                    .putLong("expiresAt", expiresAt)
                    .putString("fullName", fullName)
                    .apply();

        } catch (Exception exception) {

            throw new IllegalStateException(
                    "No se pudo guardar la sesión",
                    exception
            );
        }
    }

    public String getToken() {

        String encryptedText =
                preferences.getString("token", null);

        String ivText =
                preferences.getString("iv", null);

        if (encryptedText == null || ivText == null) {
            return null;
        }

        long expiresAt =
                preferences.getLong("expiresAt", 0L);

        if (System.currentTimeMillis() >= expiresAt) {
            clear();
            return null;
        }

        try {

            byte[] encrypted = Base64.decode(
                    encryptedText,
                    Base64.NO_WRAP
            );

            byte[] iv = Base64.decode(
                    ivText,
                    Base64.NO_WRAP
            );

            Cipher cipher = Cipher.getInstance(
                    "AES/GCM/NoPadding"
            );

            cipher.init(
                    Cipher.DECRYPT_MODE,
                    getOrCreateKey(),
                    new GCMParameterSpec(128, iv)
            );

            byte[] decrypted =
                    cipher.doFinal(encrypted);

            return new String(
                    decrypted,
                    StandardCharsets.UTF_8
            );

        } catch (Exception exception) {

            clear();
            return null;
        }
    }

    public String getFullName() {
        return preferences.getString("fullName", "");
    }

    public void clear() {
        preferences.edit().clear().apply();
    }

    private SecretKey getOrCreateKey() throws Exception {

        KeyStore keyStore =
                KeyStore.getInstance("AndroidKeyStore");

        keyStore.load(null);

        KeyStore.Entry entry =
                keyStore.getEntry(KEY_ALIAS, null);

        if (entry instanceof KeyStore.SecretKeyEntry) {

            return ((KeyStore.SecretKeyEntry) entry)
                    .getSecretKey();
        }

        KeyGenerator generator =
                KeyGenerator.getInstance(
                        KeyProperties.KEY_ALGORITHM_AES,
                        "AndroidKeyStore"
                );

        KeyGenParameterSpec specification =
                new KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT
                                | KeyProperties.PURPOSE_DECRYPT
                )
                        .setBlockModes(
                                KeyProperties.BLOCK_MODE_GCM
                        )
                        .setEncryptionPaddings(
                                KeyProperties.ENCRYPTION_PADDING_NONE
                        )
                        .build();

        generator.init(specification);

        return generator.generateKey();
    }
}