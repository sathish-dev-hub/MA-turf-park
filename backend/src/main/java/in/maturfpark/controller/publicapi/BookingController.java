package in.maturfpark.controller.publicapi;

import in.maturfpark.domain.enums.BookingSource;
import in.maturfpark.dto.request.CreateBookingRequest;
import in.maturfpark.dto.response.BookingResponse;
import in.maturfpark.service.BookingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse createBooking(@Valid @RequestBody CreateBookingRequest request) {
        return bookingService.createBooking(request, BookingSource.WEB);
    }

    @GetMapping("/{bookingCode}")
    public BookingResponse getBooking(@PathVariable String bookingCode) {
        return bookingService.getByCode(bookingCode);
    }
}
