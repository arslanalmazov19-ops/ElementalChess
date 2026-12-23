package com.elementalchess.app.security;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;

public final class PrivateFields implements AutoCloseable {
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;
    private final byte[] key;
    private boolean closed;

    public PrivateFields(char[] password, byte[] salt) throws GeneralSecurityException {
        key = PasswordHash.derive(password, salt);
    }

    public synchronized String encrypt(String value, String context) throws GeneralSecurityException {
        byte[] iv = PasswordHash.randomBytes(IV_LENGTH);
        var cipher = cipher(Cipher.ENCRYPT_MODE, iv, context);
        byte[] plain = value.getBytes(StandardCharsets.UTF_8);
        try {
            byte[] encrypted = cipher.doFinal(plain);
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(IV_LENGTH + encrypted.length).put(iv).put(encrypted).array());
        } finally {
            Arrays.fill(plain, (byte) 0);
        }
    }

    public synchronized String decrypt(String value, String context) throws GeneralSecurityException {
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException exception) {
            throw new GeneralSecurityException("Unreadable encrypted field", exception);
        }
        if (payload.length < IV_LENGTH + TAG_BITS / 8) throw new GeneralSecurityException("Incomplete encrypted field");
        var cipher = cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(payload, IV_LENGTH), context);
        byte[] plain = cipher.doFinal(payload, IV_LENGTH, payload.length - IV_LENGTH);
        try {
            return new String(plain, StandardCharsets.UTF_8);
        } finally {
            Arrays.fill(plain, (byte) 0);
        }
    }

    private Cipher cipher(int mode, byte[] iv, String context) throws GeneralSecurityException {
        if (closed) throw new GeneralSecurityException("Local session closed");
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(context.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    @Override public synchronized void close() {
        Arrays.fill(key, (byte) 0);
        closed = true;
    }
}
