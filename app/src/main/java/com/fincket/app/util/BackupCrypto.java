package com.fincket.app.util;

import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.*;

public final class BackupCrypto {
  public static final int LIMIT = 32 * 1024 * 1024;
  private static final byte[] MAGIC = {80, 70, 66, 49};

  private static Cipher cipher(int mode, char[] password, byte[] salt, byte[] iv) throws Exception {
    PBEKeySpec spec = new PBEKeySpec(password, salt, 600000, 256);
    byte[] key = null;
    try {
      key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
      Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
      c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
      c.updateAAD(MAGIC);
      return c;
    } finally {
      spec.clearPassword();
      if (key != null) Arrays.fill(key, (byte) 0);
    }
  }

  public static byte[] encrypt(byte[] data, char[] password) throws Exception {
    if (data.length > LIMIT || password.length < 8) throw new IllegalArgumentException();
    byte[] salt = new byte[16], iv = new byte[12];
    SecureRandom r = new SecureRandom();
    r.nextBytes(salt);
    r.nextBytes(iv);
    byte[] enc = cipher(Cipher.ENCRYPT_MODE, password, salt, iv).doFinal(data);
    byte[] out = new byte[32 + enc.length];
    System.arraycopy(MAGIC, 0, out, 0, 4);
    System.arraycopy(salt, 0, out, 4, 16);
    System.arraycopy(iv, 0, out, 20, 12);
    System.arraycopy(enc, 0, out, 32, enc.length);
    return out;
  }

  public static byte[] decrypt(byte[] data, char[] password) throws Exception {
    if (data.length < 48
        || data.length > LIMIT + 48
        || !Arrays.equals(MAGIC, Arrays.copyOf(data, 4))) throw new IllegalArgumentException();
    return cipher(
            Cipher.DECRYPT_MODE,
            password,
            Arrays.copyOfRange(data, 4, 20),
            Arrays.copyOfRange(data, 20, 32))
        .doFinal(data, 32, data.length - 32);
  }
}
