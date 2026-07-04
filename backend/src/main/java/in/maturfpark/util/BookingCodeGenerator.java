package in.maturfpark.util;

import java.security.SecureRandom;

public final class BookingCodeGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();

    private BookingCodeGenerator() {
    }

    /** Generates a booking code in the demo-compatible "BK-####" format. */
    public static String generate() {
        return "BK-" + (1000 + RANDOM.nextInt(9000));
    }
}
