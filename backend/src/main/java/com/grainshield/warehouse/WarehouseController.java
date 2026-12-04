package com.grainshield.warehouse;
import com.grainshield.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import jakarta.validation.Valid;
import java.time.LocalDate;
import static com.grainshield.warehouse.WarehouseDtos.*;
@RestController @RequestMapping("/api/warehouse") @RequiredArgsConstructor
public class WarehouseController {
 private final WarehouseService service;
 private final ReversalService reversal;
 private <T> ApiResponse<T> ok(T value){return ApiResponse.ok(value);}
 @GetMapping("/overview") public Object overview(){return ok(service.overview());}
 @GetMapping("/rooms") public Object rooms(){return ok(service.roomList());}
 @GetMapping("/grains") public Object grains(){return ok(service.grainList());}
 @PostMapping("/rooms") @PreAuthorize("hasRole('ADMIN')") public Object room(@Valid @RequestBody RoomInput in){return ok(service.saveRoom(null,in));}
 @PutMapping("/rooms/{id}") @PreAuthorize("hasRole('ADMIN')") public Object room(@PathVariable Long id,@Valid @RequestBody RoomInput in){return ok(service.saveRoom(id,in));}
 @DeleteMapping("/rooms/{id}") @PreAuthorize("hasRole('ADMIN')") public Object deleteRoom(@PathVariable long id){service.deleteRoom(id);return ok("已删除");}
 @PostMapping("/grains") @PreAuthorize("hasRole('ADMIN')") public Object grain(@Valid @RequestBody GrainInput in){return ok(service.saveGrain(null,in));}
 @PutMapping("/grains/{id}") @PreAuthorize("hasRole('ADMIN')") public Object grain(@PathVariable Long id,@Valid @RequestBody GrainInput in){return ok(service.saveGrain(id,in));}
 @DeleteMapping("/grains/{id}") @PreAuthorize("hasRole('ADMIN')") public Object deleteGrain(@PathVariable long id){service.deleteGrain(id);return ok("已删除");}
 @GetMapping("/stocks") public Object stocks(@RequestParam(required=false)Long roomId,@RequestParam(required=false)Long grainId){return ok(service.stocks(roomId,grainId));}
 @PutMapping("/thresholds") @PreAuthorize("hasRole('ADMIN')") public Object threshold(@Valid @RequestBody ThresholdInput in){return ok(service.threshold(in));}
 @PostMapping("/receipts") @PreAuthorize("hasAnyRole('ADMIN','NODE_MANAGER')") public Object receipt(@Valid @RequestBody ReceiptInput in){return ok(service.receipt(in));}
 @GetMapping("/outbounds") public Object outbounds(){return ok(service.outboundList());}
 @PostMapping("/outbounds") @PreAuthorize("hasAnyRole('ADMIN','NODE_MANAGER')") public Object outbound(@Valid @RequestBody OutboundInput in){return ok(service.requestOutbound(in));}
 @PostMapping("/outbounds/{id}/decision") @PreAuthorize("hasRole('ADMIN')") public Object decide(@PathVariable long id,@Valid @RequestBody DecisionInput in){return ok(service.decide(id,in));}
 @GetMapping("/transfers") public Object transfers(){return ok(service.transferList());}
 @PostMapping("/transfers") @PreAuthorize("hasAnyRole('ADMIN','NODE_MANAGER')") public Object transfer(@Valid @RequestBody TransferInput in){return ok(service.transfer(in));}
 @GetMapping("/batches") public Object batches(@RequestParam(required=false)Long roomId,@RequestParam(required=false)Long grainId){return ok(service.batchList(roomId,grainId));}
 @GetMapping("/readings") public Object readings(){return ok(service.latestReadings());}
 @PostMapping("/readings") @PreAuthorize("hasAnyRole('ADMIN','NODE_MANAGER')") public Object reading(@Valid @RequestBody ReadingInput in){return ok(service.reading(in));}
 @GetMapping("/alerts") public Object alerts(){return ok(service.alerts());}
 @GetMapping("/movements") public Object movements(@RequestParam(required=false)Long roomId,@RequestParam(required=false)Long grainId,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate start,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate end){return ok(service.movementList(roomId,grainId,start,end));}
 @GetMapping("/reports") public Object reports(@RequestParam(required=false)Long roomId,@RequestParam(required=false)Long grainId,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate start,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate end){return ok(service.report(roomId,grainId,start,end));}
 @GetMapping("/reports/export") public ResponseEntity<byte[]> export(@RequestParam(required=false)Long roomId,@RequestParam(required=false)Long grainId,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate start,@RequestParam(required=false)@DateTimeFormat(iso=DateTimeFormat.ISO.DATE)LocalDate end){return ResponseEntity.ok().header("Content-Disposition","attachment; filename=warehouse-report.csv").contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(service.export(roomId,grainId,start,end));}
 @GetMapping("/reversible") @PreAuthorize("hasRole('ADMIN')") public Object reversible(@RequestParam(required=false)Long roomId){return ok(reversal.reversible(roomId));}
 @GetMapping("/reversals") @PreAuthorize("hasRole('ADMIN')") public Object reversals(){return ok(reversal.history());}
 @PostMapping("/reversals") @PreAuthorize("hasRole('ADMIN')") public Object reverse(@Valid @RequestBody ReversalInput in){return ok(reversal.reverse(in.movementId(),in.reason()));}
}
