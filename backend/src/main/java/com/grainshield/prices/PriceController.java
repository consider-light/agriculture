package com.grainshield.prices;
import com.grainshield.dto.ApiResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.Map;
@RestController @RequestMapping("/api/prices")
public class PriceController {
 private final PriceService service;
 public PriceController(PriceService service){this.service=service;}
 @GetMapping("/dashboard") public ApiResponse<Map<String,Object>> dashboard(@RequestParam(defaultValue="RICE") String grain,@RequestParam(defaultValue="AUTO") String provider,@RequestParam(defaultValue="180") int days,@RequestParam(defaultValue="") String province,@RequestParam(defaultValue="") String keyword){return ApiResponse.ok(service.dashboard(grain,provider,days,province,keyword));}
 @PostMapping("/sync") @PreAuthorize("hasRole('ADMIN')") public ApiResponse<Map<String,Object>> sync(){return ApiResponse.ok(service.requestSync());}
}
