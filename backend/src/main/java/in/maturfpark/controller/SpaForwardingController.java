package in.maturfpark.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards client-side (React Router) routes to the SPA entry point so the
 * bundled frontend handles navigation. API endpoints ({@code /api/**}) and
 * static assets (files with an extension) are not matched here.
 */
@Controller
public class SpaForwardingController {

    @GetMapping({
            "/",
            "/turf/**",
            "/booking",
            "/gallery",
            "/contact",
            "/admin"
    })
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
