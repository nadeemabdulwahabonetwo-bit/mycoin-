package com.mycompany.mavenproject4;

import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles execution hashing iterations to find satisfying proof-of-work nonces.
 */
public final class MiningEngine {

    public static final int MIN_DISTANCE = 1;
    public static final int MAX_DISTANCE = 50;   

    public record MiningResult(boolean success, long attempts, Block mined) {
        public static MiningResult fail(long attempts) {
            return new MiningResult(false, attempts, null);
        }
        public static MiningResult ok(long attempts, Block mined) {
            return new MiningResult(true, attempts, mined);
        }
    }

    private MiningEngine() {}

    public static MiningResult mine(Block template, long maxAttempts) {
        Objects.requireNonNull(template, "template");
        if (maxAttempts < 0) throw new IllegalArgumentException("maxAttempts < 0");
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        return doMine(template, maxAttempts, n -> rnd.nextInt());
    }

    public static MiningResult mineDeterministic(Block template, long maxAttempts) {
        Objects.requireNonNull(template, "template");
        if (maxAttempts < 0) throw new IllegalArgumentException("maxAttempts < 0");
        return doMine(template, maxAttempts, MiningEngine::mixCitySeed);
    }

    private interface SeedFn { int apply(long nonce); }

    private static MiningResult doMine(Block template, long maxAttempts, SeedFn seedFn) {
        Block current = template;
        for (long attempt = 1; attempt <= maxAttempts; attempt++) {
            current = template.withNonceAndSeed(attempt, seedFn.apply(attempt));

            if (!current.meetsDifficulty()) continue;
            if (!isCombinatorialValidFromHash(current.hash())) continue;
            return MiningResult.ok(attempt, current);
        }
        return MiningResult.fail(maxAttempts);
    }

    static int[] extractDistances(String hashHex) {
        Objects.requireNonNull(hashHex, "hashHex");
        if (hashHex.length() != Block.HASH_HEX_LEN) {
            throw new IllegalArgumentException("hash must be 64 hex chars");
        }
        byte[] bytes = CryptoUtils.hexToBytes(hashHex);
        int span = MAX_DISTANCE - MIN_DISTANCE + 1;
        int[] out = new int[CityUtils.TOTAL_CITIES];
        for (int i = 0; i < out.length; i++) {
            out[i] = (Byte.toUnsignedInt(bytes[i]) % span) + MIN_DISTANCE;
        }
        return out;
    }

    public static boolean isCombinatorialValidFromHash(String hashHex) {
        int[] distances = extractDistances(hashHex);
        long[] results = CityUtils.calculateCityResults(distances);
        long sum = 0;
        for (long r : results) {
            if (r <= 0) return false;
            sum += r;
        }
        return (sum & 1L) == 0L;
    }

    private static int mixCitySeed(long nonce) {
        long z = nonce + 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return (int) z;
    }
}
