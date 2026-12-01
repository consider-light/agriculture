package com.grainshield.transport;
import com.grainshield.dto.ApiResponse;import lombok.RequiredArgsConstructor;import org.springframework.web.bind.annotation.*;import org.springframework.security.access.prepost.PreAuthorize;import org.springframework.format.annotation.DateTimeFormat;import jakarta.validation.Valid;import jakarta.validation.constraints.*;import java.time.LocalDate;
@RestController @RequestMapping("/api/transport") @RequiredArgsConstructor
public class TransportController{
 private final TransportService service;
 @GetMapping("/snapshot") public Object snapshot(@RequestParam(defaultValue="week")String period,@RequestParam(required=false)String region,@RequestParam(required=false)String grain,
 @RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate start,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate end){return ApiResponse.ok(service.snapshot(period,region,grain,start,end));}
 public record Control(@NotBlank @Pattern(regexp="START|PAUSE|RESUME|RESET|COMPLETE")String action,@DecimalMin("1") @DecimalMax("60")Double timeScale,@Positive Long taskId){}
 @PostMapping("/simulation") @PreAuthorize("hasAnyRole('ADMIN','DISPATCHER')") public Object action(@Valid @RequestBody Control input){return ApiResponse.ok(service.action(input.action(),input.timeScale(),input.taskId()));}
}
