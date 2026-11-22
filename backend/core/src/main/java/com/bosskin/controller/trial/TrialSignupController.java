package com.bosskin.controller.trial;

import com.bosskin.service.trial.TrialSignupService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Kích hoạt dùng thử (V57): trang {@code /kich-hoat.html} của trang giới thiệu gọi hai API công khai này bằng token trong email. */
@RestController
@RequestMapping("/api/v1/public/trial-signups")
@RequiredArgsConstructor
public class TrialSignupController {

    private final TrialSignupService service;

    @GetMapping("/preview")
    public TrialSignupService.Preview preview(@RequestParam String token) {
        return service.preview(token);
    }

    /** Đuôi email công ty còn dùng được không (để báo ngay khi trùng). */
    @GetMapping("/domain-check")
    public Map<String, Object> domainCheck(@RequestParam String token, @RequestParam String domain) {
        return Map.of("available", service.domainAvailable(token, domain));
    }

    @PostMapping("/activate")
    public TrialSignupService.Preview activate(@RequestBody Map<String, String> body) {
        return service.activate(body.get("token"), body.get("password"), body.get("domain"), "true".equalsIgnoreCase(body.get("acceptTerms")));
    }
}
