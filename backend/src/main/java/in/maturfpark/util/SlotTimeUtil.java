package in.maturfpark.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Canonical slot mapping for the arena.
 * Slot index 0 = 06:00 AM start; the arena is open 06:00 AM - 10:00 PM, so
 * index 15 (09:00 PM) is the last bookable start. Duration is capped elsewhere.
 */
public final class SlotTimeUtil {

    public static final int FIRST_INDEX = 0;
    public static final int LAST_INDEX = 15;
    public static final int OPEN_HOUR_24 = 6;

    private SlotTimeUtil() {
    }

    public static boolean isValidStartIndex(int index) {
        return index >= FIRST_INDEX && index <= LAST_INDEX;
    }

    /** Start label for a slot index, e.g. 13 -> "07:00 PM". */
    public static String startLabel(int index) {
        return label(OPEN_HOUR_24 + index);
    }

    /** End label for a slot index, e.g. 13 -> "08:00 PM". */
    public static String endLabel(int index) {
        return label(OPEN_HOUR_24 + index + 1);
    }

    /** Range label spanning duration hours, e.g. (13, 2) -> "07:00 PM – 09:00 PM". */
    public static String rangeLabel(int startIndex, int hours) {
        return startLabel(startIndex) + " – " + label(OPEN_HOUR_24 + startIndex + hours);
    }

    /** Parse a start label back to its slot index, or -1 if unknown. */
    public static int indexOfStartLabel(String startLabel) {
        for (int i = FIRST_INDEX; i <= LAST_INDEX; i++) {
            if (startLabel(i).equalsIgnoreCase(startLabel)) {
                return i;
            }
        }
        return -1;
    }

    /** The consecutive slot indices occupied by a booking. */
    public static List<Integer> occupiedIndices(int startIndex, int hours) {
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < hours; i++) {
            indices.add(startIndex + i);
        }
        return indices;
    }

    /** True when a start + duration fits inside the open window (ends by 10 PM). */
    public static boolean fitsWindow(int startIndex, int hours) {
        return isValidStartIndex(startIndex) && hours >= 1 && (startIndex + hours - 1) <= LAST_INDEX;
    }

    private static String label(int hour24) {
        int h = hour24 % 24;
        String meridiem = h >= 12 ? "PM" : "AM";
        int h12 = h % 12;
        if (h12 == 0) h12 = 12;
        return String.format("%02d:00 %s", h12, meridiem);
    }
}
