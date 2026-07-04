package in.maturfpark.controller.publicapi;

import in.maturfpark.dto.response.ArenaConfigResponse;
import in.maturfpark.dto.response.FacilityResponse;
import in.maturfpark.service.ConfigService;
import in.maturfpark.service.FacilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ConfigController {

    private final ConfigService configService;
    private final FacilityService facilityService;

    @GetMapping("/config/slots")
    public ArenaConfigResponse getConfig() {
        return configService.getConfig();
    }

    @GetMapping("/facilities")
    public List<FacilityResponse> getFacilities() {
        return facilityService.listActive();
    }
}
