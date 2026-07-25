package in.maturfpark.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("BookingCodeGenerator")
class BookingCodeGeneratorTest {

    private static final Pattern CODE_PATTERN = Pattern.compile("^BK-\\d{6}$");

    @Test
    @DisplayName("generates codes in the BK-###### format (6 digits, 900k space)")
    void generatesSixDigitCode() {
        for (int i = 0; i < 1_000; i++) {
            String code = BookingCodeGenerator.generate();
            assertThat(code).matches(CODE_PATTERN);
        }
    }

    @Test
    @DisplayName("numeric part always falls within [100000, 999999]")
    void codeWithinExpectedRange() {
        for (int i = 0; i < 1_000; i++) {
            int numeric = Integer.parseInt(BookingCodeGenerator.generate().substring(3));
            assertThat(numeric).isBetween(100_000, 999_999);
        }
    }

    @Test
    @DisplayName("produces very few collisions across 10k draws (widened space regression guard)")
    void lowCollisionRateOverManyDraws() {
        Set<String> seen = new HashSet<>();
        int collisions = 0;
        for (int i = 0; i < 10_000; i++) {
            if (!seen.add(BookingCodeGenerator.generate())) {
                collisions++;
            }
        }
        // With a 900k space and 10k draws, expected collisions are ~55 (birthday
        // paradox); the old 9k space would have produced thousands. Generous ceiling.
        assertThat(collisions).isLessThan(300);
    }
}
