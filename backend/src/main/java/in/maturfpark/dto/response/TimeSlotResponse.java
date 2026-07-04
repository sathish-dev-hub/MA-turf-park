package in.maturfpark.dto.response;

public record TimeSlotResponse(
        int index,
        String startTime,
        String endTime,
        String label
) {
}
