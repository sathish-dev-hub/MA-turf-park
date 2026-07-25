package in.maturfpark.util;

import java.security.SecureRandom;

public final class BookingCodeGenerator {

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final int MIN = 100_000;
	private static final int RANGE = 900_000;

	private BookingCodeGenerator() {
	}

	/**
	 * Generates a booking code in the "BK-######" format (900,000 possible codes).
	 */
	public static String generate() {
		return "BK-" + (MIN + RANDOM.nextInt(RANGE));
	}
}
