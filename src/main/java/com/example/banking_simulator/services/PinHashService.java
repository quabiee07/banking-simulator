package com.example.banking_simulator.services;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Hashes PINs as SHA-256("banking-simulator:" + pin), matching MySQL's SHA2(..., 256). */
public class PinHashService {
    private static final String PREFIX = "banking-simulator:";

    PinHashService(){

    }

    public static String hash(String pin) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((PREFIX + pin).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);   // 64 lowercase hex characters
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public static boolean verify(String pin, String storedHash) {
        return pin != null && storedHash != null
                && hash(pin).equalsIgnoreCase(storedHash);
    }
}
