package com.chatsystem.shared.crypto;

public record EncryptedPayload(byte[] ciphertext, byte[] nonce, int keyVersion) {
    public EncryptedPayload {
        if (keyVersion < 1 || nonce.length != 12 || ciphertext.length < 16) {
            throw new IllegalArgumentException("Invalid encrypted message");
        }
        ciphertext = ciphertext.clone();
        nonce = nonce.clone();
    }
    @Override public byte[] ciphertext() { return ciphertext.clone(); }
    @Override public byte[] nonce() { return nonce.clone(); }
}
