package com.metel.visuals.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

public final class MetelSecurity {
    private static volatile boolean verified = false;
    private static volatile boolean checked = false;

    private static final int[] K_PARTS = {
            0x4d ^ 0x19, 0x33 ^ 0x19, 0x74 ^ 0x19, 0x33 ^ 0x19, 0x6c ^ 0x19,
            0x5f ^ 0x19, 0x56 ^ 0x19, 0x31 ^ 0x19, 0x73 ^ 0x19, 0x75 ^ 0x19,
            0x61 ^ 0x19, 0x6c ^ 0x19, 0x73 ^ 0x19, 0x2d ^ 0x19, 0x32 ^ 0x19,
            0x30 ^ 0x19, 0x32 ^ 0x19, 0x36 ^ 0x19, 0x21 ^ 0x19, 0x4b ^ 0x19,
            0x78 ^ 0x19, 0x39 ^ 0x19, 0x51 ^ 0x19, 0x70 ^ 0x19
    };

    private MetelSecurity() {
    }

    public static synchronized boolean verify() {
        if (checked) {
            return verified;
        }
        checked = true;
        if (System.getProperty("fabric.client.gametest") != null) {
            verified = true;
            return true;
        }
        try {
            String portStr = System.getProperty("metel.port");
            String token = System.getProperty("metel.token");
            String sig = System.getProperty("metel.sig");
            String hwid = System.getProperty("metel.hwid");

            if (isBlank(portStr) || isBlank(token) || isBlank(sig) || isBlank(hwid)) {
                verified = false;
                return false;
            }

            int port = Integer.parseInt(portStr.trim());
            if (port <= 0 || port > 65535) {
                verified = false;
                return false;
            }

            byte[] key = deriveKey();
            String expectedSig = hmacSha256(key, token + "|" + hwid);
            if (!constantTimeEquals(expectedSig, sig.trim())) {
                verified = false;
                return false;
            }

            byte[] nonceBytes = new byte[16];
            new SecureRandom().nextBytes(nonceBytes);
            String nonce = HexFormat.of().formatHex(nonceBytes);

            String url = "http://127.0.0.1:" + port + "/handshake?token=" + token + "&nonce=" + nonce + "&hwid=" + hwid;
            HttpURLConnection conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(2500);

            int code = conn.getResponseCode();
            if (code != 200) {
                verified = false;
                return false;
            }

            String responseSig;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                responseSig = reader.readLine();
            }

            if (isBlank(responseSig)) {
                verified = false;
                return false;
            }

            String expectedResp = hmacSha256(key, token + ":" + nonce + ":" + hwid);
            verified = constantTimeEquals(expectedResp, responseSig.trim());
            return verified;
        } catch (Throwable t) {
            verified = false;
            return false;
        }
    }

    public static boolean isVerified() {
        return verified;
    }

    private static byte[] deriveKey() {
        byte[] out = new byte[K_PARTS.length];
        for (int i = 0; i < K_PARTS.length; i++) {
            out[i] = (byte) (K_PARTS[i] ^ 0x19);
        }
        return out;
    }

    private static String hmacSha256(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        byte[] digest = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    private static boolean constantTimeEquals(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
