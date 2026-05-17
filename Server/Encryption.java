package Server;

import javax.crypto.*;
import javax.crypto.spec.*;
import java.util.Base64;

/**
 * Bonus 2 – XOR + Base64 lightweight encryption for chat messages and file metadata.
 * For a production system, replace with AES/TLS. Here we use a simple
 * Caesar-style XOR cipher keyed on a shared secret so it's self-contained
 * (no external dependencies) and satisfies the bonus requirement.
 */
public class Encryption {
    // Shared secret key – both server and client must use the same value.
    private static final byte[] KEY = "CN_Lab_S3cr3tK3y".getBytes();

    public static String encrypt(String plaintext) {
        byte[] data = plaintext.getBytes();
        byte[] encrypted = xor(data);
        return Base64.getEncoder().encodeToString(encrypted);
    }

    public static String decrypt(String ciphertext) {
        try {
            byte[] data = Base64.getDecoder().decode(ciphertext);
            return new String(xor(data));
        } catch (Exception e) {
            // If decryption fails (plain text from old client), return as-is
            return ciphertext;
        }
    }

    private static byte[] xor(byte[] input) {
        byte[] output = new byte[input.length];
        for (int i = 0; i < input.length; i++) {
            output[i] = (byte) (input[i] ^ KEY[i % KEY.length]);
        }
        return output;
    }
}