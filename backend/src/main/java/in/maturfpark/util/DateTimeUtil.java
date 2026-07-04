package in.maturfpark.util;

import java.time.LocalDate;
import java.time.ZoneId;

public final class DateTimeUtil {

    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private DateTimeUtil() {
    }

    public static LocalDate today() {
        return LocalDate.now(IST);
    }

    public static boolean isWeekend(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case SATURDAY, SUNDAY -> true;
            default -> false;
        };
    }

    /** Monday of the week that contains the given date. */
    public static LocalDate weekStart(LocalDate date) {
        return date.minusDays((long) date.getDayOfWeek().getValue() - 1);
    }
}
