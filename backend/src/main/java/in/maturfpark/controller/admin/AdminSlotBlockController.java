package in.maturfpark.controller.admin;

import in.maturfpark.dto.request.CreateSlotBlockRequest;
import in.maturfpark.dto.response.SlotBlockResponse;
import in.maturfpark.service.SlotBlockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/slot-blocks")
@RequiredArgsConstructor
public class AdminSlotBlockController {

    private final SlotBlockService slotBlockService;

    @GetMapping
    public List<SlotBlockResponse> listBlocks() {
        return slotBlockService.listActive();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SlotBlockResponse createBlock(@Valid @RequestBody CreateSlotBlockRequest request) {
        return slotBlockService.createBlock(request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void releaseBlock(@PathVariable Long id) {
        slotBlockService.releaseBlock(id);
    }
}
