package in.maturfpark.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DateTimeUtil")
class DateTimeUtilTest {

    @Test
    @DisplayName("today() is expressed in the Asia/Kolkata zone")
    void todayUsesIstZone() {
        assertThat(DateTimeUtil.today()).isEqualTo(LocalDate.now(DateTimeUtil.IST));
    }

    @ParameterizedTest(name = "{0} weekend={1}")
    @CsvSource({
            "2026-07-18, true",   // Saturday
            "2026-07-19, true",   // Sunday
            "2026-07-20, false",  // Monday
            "2026-07-17, false"   // Friday
    })
    @DisplayName("isWeekend detects Saturday and Sunday")
    void detectsWeekend(String iso, boolean expected) {
        assertThat(DateTimeUtil.isWeekend(LocalDate.parse(iso))).isEqualTo(expected);
    }

    @Test
    @DisplayName("weekStart returns the Monday of the containing week")
    void weekStartReturnsMonday() {
        // 2026-07-18 is a Saturday; its week starts Monday 2026-07-13.
        LocalDate weekStart = DateTimeUtil.weekStart(LocalDate.parse("2026-07-18"));
        assertThat(weekStart).isEqualTo(LocalDate.parse("2026-07-13"));
        assertThat(weekStart.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
    }

    @Test
    @DisplayName("weekStart is idempotent when the date is already a Monday")
    void weekStartIdempotentOnMonday() {
        LocalDate monday = LocalDate.parse("2026-07-13");
        assertThat(DateTimeUtil.weekStart(monday)).isEqualTo(monday);
    }
}
