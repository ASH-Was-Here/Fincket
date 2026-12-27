import com.fincket.app.util.BackupCrypto;
import java.util.Arrays;

public class BackupCryptoTest {
  public static void main(String[] args) throws Exception {
    char[] p = "test-password".toCharArray();
    byte[] data = {1, 2, 3};
    byte[] a = BackupCrypto.encrypt(data, p), b = BackupCrypto.encrypt(data, p);
    if (!Arrays.equals(data, BackupCrypto.decrypt(a, p))) throw new AssertionError();
    if (Arrays.equals(a, b)) throw new AssertionError();
    reject(a, "wrong-password".toCharArray());
    a[a.length - 1] ^= 1;
    reject(a, p);
    reject(new byte[10], p);
    System.out.println("5 checks passed");
  }

  static void reject(byte[] data, char[] p) throws Exception {
    try {
      BackupCrypto.decrypt(data, p);
    } catch (java.security.GeneralSecurityException | IllegalArgumentException expected) {
      return;
    }
    throw new AssertionError();
  }
}
