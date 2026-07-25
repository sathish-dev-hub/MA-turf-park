package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.OtpVerification;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.support.AbstractRepositoryTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("OtpVerificationRepository (Postgres)")
class OtpVerificationRepositoryTest extends AbstractRepositoryTest {

    private static final String MOBILE = "9876543210";

    @Autowired private OtpVerificationRepository repository;
    @Autowired private TestEntityManager em;

    private OtpVerification otp(String hash, boolean used, OffsetDateTime createdAt) {
        return OtpVerification.builder()
                .mobileNumber(MOBILE).otpCode(hash).purpose(OtpPurpose.REGISTRATION)
                .attempts((short) 0).expiresAt(OffsetDateTime.now().plusMinutes(5))
                .used(used).createdAt(createdAt)
                .build();
    }

    @Test
    @DisplayName("findFirst...OrderByCreatedAtDesc returns the newest code")
    void returnsNewestCode() {
        repository.saveAndFlush(otp("older", false, OffsetDateTime.now().minusMinutes(10)));
        repository.saveAndFlush(otp("newest", false, OffsetDateTime.now().minusMinutes(1)));

        Optional<OtpVerification> latest =
                repository.findFirstByMobileNumberAndPurposeOrderByCreatedAtDesc(MOBILE, OtpPurpose.REGISTRATION);

        assertThat(latest).isPresent();
        assertThat(latest.get().getOtpCode()).isEqualTo("newest");
    }

    @Test
    @DisplayName("invalidateActive marks every outstanding code as used")
    void invalidatesActiveCodes() {
        repository.saveAndFlush(otp("a", false, OffsetDateTime.now().minusMinutes(2)));
        repository.saveAndFlush(otp("b", false, OffsetDateTime.now().minusMinutes(1)));

        repository.invalidateActive(MOBILE, OtpPurpose.REGISTRATION);
        em.flush();
        em.clear();

        assertThat(repository.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(
                MOBILE, OtpPurpose.REGISTRATION)).isEmpty();
    }

    @Test
    @DisplayName("findFirst...UsedFalse ignores already-used codes")
    void ignoresUsedCodes() {
        repository.saveAndFlush(otp("used", true, OffsetDateTime.now().minusMinutes(1)));
        repository.saveAndFlush(otp("active", false, OffsetDateTime.now().minusMinutes(2)));

        Optional<OtpVerification> candidate =
                repository.findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(
                        MOBILE, OtpPurpose.REGISTRATION);

        assertThat(candidate).isPresent();
        assertThat(candidate.get().getOtpCode()).isEqualTo("active");
    }
}
