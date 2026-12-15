package com.example.confirmations.idempotency;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 fingerprint of a request, used to spot a reused Idempotency-Key with a different body. */
public final class RequestHash {

    private RequestHash() {
    }

    /**
     * Hashes the request's toString(). For a record, toString() lists every field in order,
     * so two requests with equal fields always give the same hash.
     */
    public static String of(Object request) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(request.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);   // every JDK has it
        }
    }
}
