package in.maturfpark.controller.user;

import in.maturfpark.dto.response.BookingResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.SecurityUtil;
import in.maturfpark.security.UserPrincipal;
import in.maturfpark.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Customer-scoped booking endpoints (ROLE_USER, secured under {@code /api/v1/user/**}).
 * Backs the "My Bookings" live-tracking screen: the frontend polls this to reflect
 * status changes (Pending → Confirmed / Rejected / Cancelled) without a manual refresh.
 */
@RestController
@RequestMapping("/api/v1/user/bookings")
@RequiredArgsConstructor
public class UserBookingController {

    private final BookingService bookingService;

    @GetMapping
    public List<BookingResponse> myBookings() {
        return bookingService.listForMobile(requireUser().mobileNumber());
    }

    /** Customer self-cancellation (allowed only &gt; 2 hours before the slot). */
    @PostMapping("/{code}/cancel")
    public BookingResponse cancel(@PathVariable String code) {
        return bookingService.cancelOwnBooking(requireUser().mobileNumber(), code);
    }

    private UserPrincipal requireUser() {
        UserPrincipal user = SecurityUtil.currentUser();
        if (user == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Please sign in to manage your bookings.");
        }
        return user;
    }
}
