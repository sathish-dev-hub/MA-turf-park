package in.maturfpark.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SlotTimeUtil")
class SlotTimeUtilTest {

    @ParameterizedTest(name = "index {0} -> start label {1}")
    @CsvSource({
            "0, 06:00 AM",
            "6, 12:00 PM",
            "7, 01:00 PM",
            "13, 07:00 PM",
            "15, 09:00 PM"
    })
    @DisplayName("startLabel maps slot index to the 12-hour clock start time")
    void startLabelMapsCorrectly(int index, String expected) {
        assertThat(SlotTimeUtil.startLabel(index)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "index {0} -> end label {1}")
    @CsvSource({
            "0, 07:00 AM",
            "15, 10:00 PM"
    })
    @DisplayName("endLabel is one hour after the start")
    void endLabelMapsCorrectly(int index, String expected) {
        assertThat(SlotTimeUtil.endLabel(index)).isEqualTo(expected);
    }

    @Test
    @DisplayName("rangeLabel spans the full duration")
    void rangeLabelSpansDuration() {
        assertThat(SlotTimeUtil.rangeLabel(13, 2)).isEqualTo("07:00 PM – 09:00 PM");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 5, 15})
    @DisplayName("isValidStartIndex accepts indices within the open window")
    void acceptsValidIndices(int index) {
        assertThat(SlotTimeUtil.isValidStartIndex(index)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 16, 99})
    @DisplayName("isValidStartIndex rejects indices outside the open window")
    void rejectsInvalidIndices(int index) {
        assertThat(SlotTimeUtil.isValidStartIndex(index)).isFalse();
    }

    @Test
    @DisplayName("occupiedIndices returns the consecutive indices a booking spans")
    void occupiedIndicesAreConsecutive() {
        assertThat(SlotTimeUtil.occupiedIndices(5, 3)).containsExactly(5, 6, 7);
        assertThat(SlotTimeUtil.occupiedIndices(10, 1)).containsExactly(10);
    }

    @Test
    @DisplayName("fitsWindow allows a booking that ends exactly at closing (index 15, 1h)")
    void fitsWindowAtClosingBoundary() {
        assertThat(SlotTimeUtil.fitsWindow(15, 1)).isTrue();
    }

    @Test
    @DisplayName("fitsWindow rejects a booking that would run past closing")
    void fitsWindowRejectsOverrun() {
        assertThat(SlotTimeUtil.fitsWindow(15, 2)).isFalse();
        assertThat(SlotTimeUtil.fitsWindow(14, 3)).isFalse();
    }

    @Test
    @DisplayName("fitsWindow rejects zero/negative durations and invalid starts")
    void fitsWindowRejectsBadInput() {
        assertThat(SlotTimeUtil.fitsWindow(5, 0)).isFalse();
        assertThat(SlotTimeUtil.fitsWindow(-1, 1)).isFalse();
    }

    @Test
    @DisplayName("indexOfStartLabel round-trips with startLabel and returns -1 for unknown")
    void indexOfStartLabelRoundTrips() {
        for (int i = SlotTimeUtil.FIRST_INDEX; i <= SlotTimeUtil.LAST_INDEX; i++) {
            assertThat(SlotTimeUtil.indexOfStartLabel(SlotTimeUtil.startLabel(i))).isEqualTo(i);
        }
        assertThat(SlotTimeUtil.indexOfStartLabel("11:59 PM")).isEqualTo(-1);
    }

    @Test
    @DisplayName("occupiedIndices returns an empty list for zero hours")
    void occupiedIndicesEmptyForZeroHours() {
        List<Integer> indices = SlotTimeUtil.occupiedIndices(5, 0);
        assertThat(indices).isEmpty();
    }
}
