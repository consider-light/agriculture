package com.grainshield.warehouse;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
public final class WarehouseDtos {
 private WarehouseDtos(){}
 public record RoomInput(@NotBlank @Size(max=32) String code,@NotBlank @Size(max=64) String name,@NotNull Long warehouseId,
  @NotNull @DecimalMin("0.01") @Digits(integer=9,fraction=2) BigDecimal capacity,
  @NotNull @DecimalMin("-10") @DecimalMax("60") BigDecimal maxTemperature,
  @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal maxHumidity){}
 public record GrainInput(@NotBlank @Size(max=32) String code,@NotBlank @Size(max=40) String name,@NotBlank @Size(max=10) String unit,@Size(max=200) String remark){}
 public record ReceiptInput(@NotNull Long roomId,@NotNull Long grainId,
  @NotNull @DecimalMin("0.01") @Digits(integer=9,fraction=2) BigDecimal quantity,
  @NotNull @PastOrPresent LocalDate businessDate,@NotBlank @Size(max=64) String batchNo,
  @NotNull @PastOrPresent LocalDate productionDate,@NotBlank @Size(max=64) String requestKey,@Size(max=300) String remark){}
 public record OutboundInput(@NotNull Long roomId,@NotNull Long grainId,
  @NotNull @DecimalMin("0.01") @Digits(integer=9,fraction=2) BigDecimal quantity,
  @NotNull @PastOrPresent LocalDate businessDate,@NotBlank @Size(max=64) String requestKey,@Size(max=300) String remark){}
 public record TransferInput(@NotNull Long sourceRoomId,@NotNull Long targetRoomId,@NotNull Long grainId,
  @NotNull @DecimalMin("0.01") @Digits(integer=9,fraction=2) BigDecimal quantity,
  @NotNull @PastOrPresent LocalDate businessDate,@NotBlank @Size(max=64) String requestKey,@Size(max=300) String remark){}
 public record ThresholdInput(@NotNull Long roomId,@NotNull Long grainId,@NotNull @DecimalMin("0") @Digits(integer=9,fraction=2) BigDecimal minStock){}
 public record ReadingInput(@NotNull Long roomId,@NotNull @DecimalMin("-30") @DecimalMax("80") BigDecimal temperature,@NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal humidity){}
 public record DecisionInput(@NotBlank @Pattern(regexp="APPROVE|REJECT") String decision,@Size(max=300) String note){}
 public record ReversalInput(@NotNull Long movementId,@NotBlank @Size(max=300) String reason){}
}
