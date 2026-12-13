package com.executr.util;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

public final class UuidV7Generator {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7Generator() {
    }

    public static UUID generate() {
        long epochMillis = Instant.now().toEpochMilli();

        // 48-bit timestamp in top 48 bits of msb, 4-bit version (0111 = 7), 12-bit random
        long randA = RANDOM.nextLong() & 0x0FFFL;
        long msb = ((epochMillis & 0x0000FFFFFFFFFFFFL) << 16)
                | (0x7000L)
                | randA;

        // 2-bit variant (10xx) + 62-bit random
        long randB = RANDOM.nextLong();
        long lsb = (randB & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;

        return new UUID(msb, lsb);
    }
}