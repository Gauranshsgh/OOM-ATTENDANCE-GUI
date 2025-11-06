import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * A utility class for AES encryption and decryption.
 * All messages will pass through this class.
 */
public class EncryptionUtil {

    // This key MUST be 16, 24, or 32 bytes long for AES.
    // ** KEEP THIS KEY SECRET! **
    private static final String SECRET_KEY = "MyProjectSecretK"; // 16 bytes/chars
    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/ECB/PKCS5Padding";

    /**
     * Encrypts a plain text string.
     * @param plainText The text to encrypt.
     * @return The Base64-encoded encrypted string.
     * @throws Exception if encryption fails.
     */
    public static String encrypt(String plainText) {
        try {
            SecretKeySpec key = new SecretKeySpec(SECRET_KEY.getBytes(StandardCharsets.UTF_8), ALGORITHM);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] encryptedBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encryptedBytes);
        } catch (Exception e) {
            System.err.println("Error while encrypting: " + e.getMessage());
            e.printStackTrace();
            return null; // Or re-throw the exception
        }
    }

    /**
     * Decrypts a Base64-encoded encrypted string.
     * @param encryptedText The text to decrypt.
     * @return The original plain text string.
     * @throws Exception if decryption fails.
     */
    public static String decrypt(String encryptedText) {
        try {
            SecretKeySpec key = new SecretKeySpec(SECRET_KEY.getBytes(StandardCharsets.UTF_8), ALGORITHM);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key);
            byte[] decodedBytes = Base64.getDecoder().decode(encryptedText);
            byte[] decryptedBytes = cipher.doFinal(decodedBytes);
            return new String(decryptedBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.err.println("Error while decrypting: " + e.getMessage());
            e.printStackTrace();
            return "[Decryption Error]"; // Return a safe string
        }
    }

    // A small test
    public static void main(String[] args) {
        String original = "Hello, this is a secret message.";
        String encrypted = encrypt(original);
        String decrypted = decrypt(encrypted);

        System.out.println("Original:  " + original);
        System.out.println("Encrypted: " + encrypted);
        System.out.println("Decrypted: " + decrypted);
    }
}