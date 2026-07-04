package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.OtpVerification;
import in.maturfpark.domain.enums.OtpPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OtpVerificationRepository extends JpaRepository<OtpVerification, Long> {

    /** Latest OTP for a mobile+purpose regardless of state — used for the resend cool-down check. */
    Optional<OtpVerification> findFirstByMobileNumberAndPurposeOrderByCreatedAtDesc(
            String mobileNumber, OtpPurpose purpose);

    /** Latest still-usable OTP for a mobile+purpose — the candidate to verify against. */
    Optional<OtpVerification> findFirstByMobileNumberAndPurposeAndUsedFalseOrderByCreatedAtDesc(
            String mobileNumber, OtpPurpose purpose);

    /** Invalidate any outstanding codes before issuing a fresh one (only the newest OTP stays valid). */
    @Modifying
    @Query("UPDATE OtpVerification o SET o.used = true "
            + "WHERE o.mobileNumber = :mobileNumber AND o.purpose = :purpose AND o.used = false")
    void invalidateActive(@Param("mobileNumber") String mobileNumber, @Param("purpose") OtpPurpose purpose);
}
