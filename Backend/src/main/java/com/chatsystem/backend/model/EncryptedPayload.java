package com.chatsystem.backend.model;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class EncryptedPayload {
    private final byte[] ciphertext;
    private final byte[] nonce;
    private final int keyVersion;

    public EncryptedPayload(byte[] ciphertext, byte[] nonce, int keyVersion) {
        this.ciphertext = ciphertext;
        this.nonce = nonce;
        this.keyVersion = keyVersion;
    }

    public byte[] getCiphertext() {
        return ciphertext;
    }

    public byte[] getNonce() {
        return nonce;
    }

    public int getKeyVersion() {
        return keyVersion;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("ciphertext", ciphertext == null ? null : Base64.getEncoder().encodeToString(ciphertext));
        map.put("nonce", nonce == null ? null : Base64.getEncoder().encodeToString(nonce));
        map.put("keyVersion", keyVersion);
        return map;
    }
}
