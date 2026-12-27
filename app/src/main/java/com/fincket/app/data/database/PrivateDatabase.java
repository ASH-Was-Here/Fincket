package com.fincket.app.data.database;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory;

/** Each install has its own SQLCipher secret. Only a Keystore-wrapped copy is persisted. */
final class PrivateDatabase {
  private static final String ALIAS = "fincket.local.v1";

  private PrivateDatabase() {}

  static androidx.sqlite.db.SupportSQLiteOpenHelper.Factory factory(Context context) {
    System.loadLibrary("sqlcipher");
    // FincketApp constructs Room on its storage executor before showing content.
    return config -> new SupportOpenHelperFactory(unseal(context)).create(config);
  }

  private static synchronized byte[] unseal(Context context) {
    try {
      SharedPreferences p = context.getSharedPreferences("private_storage", Context.MODE_PRIVATE);
      KeyStore store = KeyStore.getInstance("AndroidKeyStore");
      store.load(null);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      String sealed = p.getString("sealed", null);
      if (sealed != null) {
        SecretKey key = (SecretKey) store.getKey(ALIAS, null);
        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            new GCMParameterSpec(128, Base64.decode(p.getString("iv", ""), Base64.NO_WRAP)));
        return cipher.doFinal(Base64.decode(sealed, Base64.NO_WRAP));
      }
      if (context.getDatabasePath("fincket.db").exists())
        throw new IllegalStateException("Missing key");
      KeyGenerator gen =
          KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
      gen.init(
          new KeyGenParameterSpec.Builder(
                  ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
              .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
              .setKeySize(256)
              .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
              .build());
      cipher.init(Cipher.ENCRYPT_MODE, gen.generateKey());
      byte[] secret = new byte[32];
      new SecureRandom().nextBytes(secret);
      if (!p.edit()
          .putString("iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP))
          .putString("sealed", Base64.encodeToString(cipher.doFinal(secret), Base64.NO_WRAP))
          .commit()) throw new IllegalStateException("Cannot save key");
      return secret;
    } catch (Exception e) {
      throw new IllegalStateException("Private storage unavailable", e);
    }
  }
}
