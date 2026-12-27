package net.milliondollarswords.economy;

import java.util.Locale;

/** Pure helpers for money maths and formatting. */
public final class Money {
	public static final long MAX = 999_999_999_999L;

	private Money() {
	}

	public static String format(long amount) {
		return String.format(Locale.US, "$%,d", amount);
	}

	/** Adds without overflowing and keeps the result between 0 and {@link #MAX}. */
	public static long add(long balance, long change) {
		long result;

		try {
			result = Math.addExact(balance, change);
		} catch (ArithmeticException e) {
			result = change > 0 ? MAX : 0;
		}

		return clamp(result);
	}

	public static long clamp(long amount) {
		return Math.clamp(amount, 0L, MAX);
	}

	/** Multiplies a unit price by a count without overflowing. */
	public static long times(long price, int count) {
		try {
			return clamp(Math.multiplyExact(price, (long) count));
		} catch (ArithmeticException e) {
			return MAX;
		}
	}
}
