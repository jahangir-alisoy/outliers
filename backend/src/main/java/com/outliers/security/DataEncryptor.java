package com.outliers.security;

import com.outliers.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

@Slf4j
@Component
public class DataEncryptor {
    public static final String TEXT_PREFIX = "enc1:";
    private static final String DEVELOPMENT_KEY = "outliers-local-development-encryption-key";
    private static final String TEXT_FORMAT = "enc1:%s:%s";
    private static final char SEPARATOR = ':';
    private static final byte[] FILE_MAGIC = "OXE1".getBytes(StandardCharsets.US_ASCII);
    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final String AES = "AES";
    private static final String HMAC = "HmacSHA256";
    private static final String SHA_256 = "SHA-256";
    private static final String AES_LABEL = "outliers/aes/v1";
    private static final String INDEX_LABEL = "outliers/index/v1";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int KEY_ID_BYTES = 4;
    private static final HexFormat HEX = HexFormat.of();

    private final SecureRandom random = new SecureRandom();
    private final Key current;
    private final Map<String, Key> keys = new LinkedHashMap<>();
    private final SecretKeySpec indexKey;
    private final boolean developmentKey;

    public DataEncryptor(AppProperties properties) {
        String secret = properties.encryptionKey() == null ? "" : properties.encryptionKey().strip();
        developmentKey = secret.isEmpty();
        String master = developmentKey ? DEVELOPMENT_KEY : secret;
        current = derive(master);
        keys.put(current.id(), current);
        Key development = derive(DEVELOPMENT_KEY);
        keys.putIfAbsent(development.id(), development);
        indexKey = new SecretKeySpec(hmac(master.getBytes(StandardCharsets.UTF_8), INDEX_LABEL), HMAC);
    }

    public boolean usesDevelopmentKey() {
        return developmentKey;
    }

    public String currentTextPrefix() {
        return TEXT_FORMAT.formatted(current.id(), "");
    }

    public byte[] currentFileHeader() {
        return concat(FILE_MAGIC, current.idBytes());
    }

    public String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        byte[] iv = randomIv();
        byte[] sealed = seal(Cipher.ENCRYPT_MODE, current, iv, plain.getBytes(StandardCharsets.UTF_8));
        return TEXT_FORMAT.formatted(current.id(), Base64.getEncoder().encodeToString(concat(iv, sealed)));
    }

    public String decrypt(String stored) {
        if (stored == null || !stored.startsWith(TEXT_PREFIX)) {
            return stored;
        }
        int split = stored.indexOf(SEPARATOR, TEXT_PREFIX.length());
        Key key = split < 0 ? null : keys.get(stored.substring(TEXT_PREFIX.length(), split));
        if (key == null) {
            return stored;
        }
        try {
            byte[] packed = Base64.getDecoder().decode(stored.substring(split + 1));
            byte[] plain = seal(Cipher.DECRYPT_MODE, key, Arrays.copyOf(packed, IV_BYTES),
                    Arrays.copyOfRange(packed, IV_BYTES, packed.length));
            return new String(plain, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            log.error("Could not decrypt a stored value: {}", exception.getMessage());
            return stored;
        }
    }

    public byte[] encrypt(byte[] plain) {
        byte[] iv = randomIv();
        return concat(currentFileHeader(), iv, seal(Cipher.ENCRYPT_MODE, current, iv, plain));
    }

    public byte[] decrypt(byte[] stored) {
        int header = FILE_MAGIC.length + KEY_ID_BYTES;
        if (stored == null || stored.length < header + IV_BYTES
                || !Arrays.equals(stored, 0, FILE_MAGIC.length, FILE_MAGIC, 0, FILE_MAGIC.length)) {
            return stored;
        }
        Key key = keys.get(HEX.formatHex(stored, FILE_MAGIC.length, header));
        if (key == null) {
            throw new IllegalStateException("File was encrypted with an unknown key");
        }
        return seal(Cipher.DECRYPT_MODE, key, Arrays.copyOfRange(stored, header, header + IV_BYTES),
                Arrays.copyOfRange(stored, header + IV_BYTES, stored.length));
    }

    public String emailIndex(String email) {
        return blindIndex(email.strip().toLowerCase(Locale.ROOT));
    }

    public String blindIndex(String value) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(indexKey);
            return HEX.formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private byte[] randomIv() {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        return iv;
    }

    private static byte[] seal(int mode, Key key, byte[] iv, byte[] input) {
        try {
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(mode, key.spec(), new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static Key derive(String secret) {
        byte[] aes = hmac(secret.getBytes(StandardCharsets.UTF_8), AES_LABEL);
        try {
            byte[] id = Arrays.copyOf(MessageDigest.getInstance(SHA_256).digest(aes), KEY_ID_BYTES);
            return new Key(HEX.formatHex(id), id, new SecretKeySpec(aes, AES));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static byte[] hmac(byte[] key, String label) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(key, HMAC));
            return mac.doFinal(label.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static byte[] concat(byte[]... parts) {
        int length = Arrays.stream(parts).mapToInt(part -> part.length).sum();
        byte[] result = new byte[length];
        int offset = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, result, offset, part.length);
            offset += part.length;
        }
        return result;
    }

    private record Key(String id, byte[] idBytes, SecretKeySpec spec) {
    }
}
