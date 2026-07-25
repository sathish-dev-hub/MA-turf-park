package in.maturfpark.controller.admin;

import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.dto.request.UpdateBookingStatusRequest;
import in.maturfpark.dto.response.AdminBookingResponse;
import in.maturfpark.dto.response.PagedResponse;
import in.maturfpark.service.BookingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/admin/bookings")
@RequiredArgsConstructor
@Validated
public class AdminBookingController {

    private final BookingService bookingService;
    @GetMapping
    public PagedResponse<AdminBookingResponse> search(
            @RequestParam(required = false) String turfId,
            @RequestParam(required = false) BookingStatus status,
            @RequestParam(required = false, name = "q") String query,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(200) int size) {

        // "turfId" here is the turf's public slug, not the internal DB id — matches
        // the convention used by every other turf-referencing DTO in this API.
        Page<AdminBookingResponse> result = bookingService.search(
                turfId, status, query, dateFrom, dateTo,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return PagedResponse.from(result);
    }

    @GetMapping("/{id}")
    public AdminBookingResponse getBooking(@PathVariable Long id) {
        return bookingService.getAdminBooking(id);
    }

    @PatchMapping("/{id}/status")
    public AdminBookingResponse updateStatus(@PathVariable Long id,
                                             @Valid @RequestBody UpdateBookingStatusRequest request) {
        return bookingService.updateStatus(id, request);
    }

    @PostMapping("/{id}/approve")
    public AdminBookingResponse approve(@PathVariable Long id,
                                        @RequestParam(required = false) @Size(max = 200) String reason) {
        return bookingService.approve(id, reason);
    }

    @PostMapping("/{id}/reject")
    public AdminBookingResponse reject(@PathVariable Long id,
                                       @RequestParam(required = false) @Size(max = 200) String reason) {
        return bookingService.reject(id, reason);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBooking(@PathVariable Long id) {
        bookingService.deleteBooking(id);
    }
}
