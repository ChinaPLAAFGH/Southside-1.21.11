package dev.southside.music.netease;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * 网易云 API 加密，兼容 weapi/eapi 协议。
 * 参照 Netodia (Rust) 实现，不依赖 JS 运行时。
 */
final class NeteaseCrypto {
    private static final byte[] EAPI_KEY = "e82ckenh8dichen8".getBytes(StandardCharsets.UTF_8);
    private static final String RSA_MODULUS = "e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b725152b3ab17a876aea8a5aa76d2e417629ec4ee341f56135fccf695280104e0312ecbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b424d813cfe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7";
    private static final byte[] WEAPI_KEY_PRESET = "0CoJUm6Qyw8W8jud".getBytes(StandardCharsets.UTF_8);
    private static final byte[] WEAPI_IV = "0102030405060708".getBytes(StandardCharsets.UTF_8);

    private NeteaseCrypto() {}

    static String md5Hex(byte[] input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input);
            return hex(digest, false);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static String hex(byte[] bytes, boolean uppercase) {
        char[] digits = (uppercase ? "0123456789ABCDEF" : "0123456789abcdef").toCharArray();
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(digits[(b >> 4) & 0xF]);
            sb.append(digits[b & 0xF]);
        }
        return sb.toString();
    }

    static byte[] eapiKey() {
        return EAPI_KEY.clone();
    }

    /**
     * WEAPI 加密：用于 PC 端接口（music.163.com/weapi/*）
     */
    static Map<String, String> weapi(String json) {
        byte[] randomKey = new byte[16];
        new Random().nextBytes(randomKey);
        String base62 = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        for (int i = 0; i < 16; i++) {
            randomKey[i] = (byte) base62.charAt((randomKey[i] & 0xFF) % base62.length());
        }
        return weapiWithKey(json, randomKey);
    }

    private static Map<String, String> weapiWithKey(String json, byte[] key) {
        try {
            byte[] first = aes128CbcEncrypt(json.getBytes(StandardCharsets.UTF_8), WEAPI_KEY_PRESET, WEAPI_IV);
            String firstB64 = Base64.getEncoder().encodeToString(first);
            byte[] second = aes128CbcEncrypt(firstB64.getBytes(StandardCharsets.UTF_8), key, WEAPI_IV);
            String params = Base64.getEncoder().encodeToString(second);

            byte[] reversed = new byte[16];
            for (int i = 0; i < 16; i++) reversed[i] = key[15 - i];
            BigInteger modulus = new BigInteger(RSA_MODULUS, 16);
            BigInteger encrypted = new BigInteger(1, reversed).modPow(BigInteger.valueOf(65537), modulus);
            String encSecKey = String.format("%0256x", encrypted);

            Map<String, String> form = new LinkedHashMap<>();
            form.put("params", params);
            form.put("encSecKey", encSecKey);
            return form;
        } catch (Exception e) {
            throw new RuntimeException("WEAPI encrypt failed", e);
        }
    }

    /**
     * EAPI 加密：用于客户端接口（interfacepc.music.163.com/eapi/*）
     */
    static Map<String, String> eapi(String path, String json) {
        try {
            String digest = md5Hex(("nobody" + path + "use" + json + "md5forencrypt").getBytes(StandardCharsets.UTF_8));
            String plain = path + "-36cd479b6b5-" + json + "-36cd479b6b5-" + digest;
            byte[] encrypted = aes128EcbEncrypt(plain.getBytes(StandardCharsets.UTF_8), EAPI_KEY);
            Map<String, String> form = new LinkedHashMap<>();
            form.put("params", hex(encrypted, true));
            return form;
        } catch (Exception e) {
            throw new RuntimeException("EAPI encrypt failed", e);
        }
    }

    private static byte[] aes128CbcEncrypt(byte[] plaintext, byte[] key, byte[] iv) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
        return cipher.doFinal(plaintext);
    }

    private static byte[] aes128EcbEncrypt(byte[] plaintext, byte[] key) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"));
        return cipher.doFinal(plaintext);
    }

    static byte[] aes128EcbDecrypt(byte[] ciphertext, byte[] key) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"));
        return cipher.doFinal(ciphertext);
    }
}
