package com.pratik.orderflow.order;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.SortedMap;
import java.util.stream.Collectors;

/** SHA-256 fingerprint of a request, so a reused Idempotency-Key with a different body is detected. */
final class RequestHasher {

    private RequestHasher() {
    }

    /** items must be sorted (SortedMap) so the same request always produces the same hash. */
    static String hash(SortedMap<String, Integer> items) {
        String canonical = items.entrySet().stream()
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JDK", e);
        }
    }
}
