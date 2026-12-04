package com.chatsystem.shared.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.*;
import javax.crypto.spec.*;

public final class GroupCryptoService {
    private static final OAEPParameterSpec OAEP = new OAEPParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);
    private final SecureRandom random = new SecureRandom();

    public SecretKey generateGroupKey() throws GeneralSecurityException {
        KeyGenerator generator = KeyGenerator.getInstance("AES");
        generator.init(256, random);
        return generator.generateKey();
    }

    public byte[] wrapKey(SecretKey key, PublicKey recipient) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");
        cipher.init(Cipher.WRAP_MODE, recipient, OAEP, random);
        return cipher.wrap(key);
    }

    public byte[] openChallenge(byte[] encrypted, PrivateKey localKey) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("RSA/ECB/OAEPPadding");
        cipher.init(Cipher.DECRYPT_MODE, localKey, OAEP);
        return cipher.doFinal(encrypted);
    }

    public SecretKey unwrapKey(byte[] wrappedKey, PrivateKey localKey) throws GeneralSecurityException {
        byte[] raw = openChallenge(wrappedKey, localKey);
        try {
            if (raw.length != 32) throw new InvalidKeyException("Invalid group key length");
            return new SecretKeySpec(raw, "AES");
        } finally {
            Arrays.fill(raw, (byte) 0);
        }
    }

    public EncryptedPayload encrypt(long groupId, long senderId, int version, String text, SecretKey key)
            throws GeneralSecurityException {
        byte[] nonce = new byte[12];
        random.nextBytes(nonce);
        Cipher cipher = messageCipher(Cipher.ENCRYPT_MODE, groupId, senderId, version, key, nonce);
        return new EncryptedPayload(cipher.doFinal(text.getBytes(StandardCharsets.UTF_8)), nonce, version);
    }

    public String decrypt(long groupId, long senderId, EncryptedPayload payload, SecretKey key)
            throws GeneralSecurityException {
        Cipher cipher = messageCipher(Cipher.DECRYPT_MODE, groupId, senderId, payload.keyVersion(), key, payload.nonce());
        return new String(cipher.doFinal(payload.ciphertext()), StandardCharsets.UTF_8);
    }

    private Cipher messageCipher(int mode, long groupId, long senderId, int version, SecretKey key, byte[] nonce)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(128, nonce));
        cipher.updateAAD(ByteBuffer.allocate(20).putLong(groupId).putLong(senderId).putInt(version).array());
        return cipher;
    }

    public static String fingerprint(PublicKey key) throws GeneralSecurityException {
        return HexFormat.ofDelimiter(":").withUpperCase().formatHex(
                MessageDigest.getInstance("SHA-256").digest(key.getEncoded()));
    }
}
