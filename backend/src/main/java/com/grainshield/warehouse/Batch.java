package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import com.grainshield.entity.SupplyNode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter @Setter @Entity(name="WarehouseBatch") @Table(name="wh_batch",uniqueConstraints=@UniqueConstraint(columnNames={"room_id","grain_id","batch_no"}))
public class Batch extends BaseEntity {
@ManyToOne(optional=false) @JoinColumn(name="room_id",nullable=false) private Room room;
@ManyToOne(optional=false) @JoinColumn(name="grain_id",nullable=false) private Grain grain;
@Column(nullable=false,length=64) private String batchNo;
@Column(nullable=false) private LocalDate productionDate;
@Column(nullable=false) private LocalDate receivedOn;
@Column(nullable=false,precision=14,scale=2) private BigDecimal receivedQuantity=BigDecimal.ZERO;
@Column(nullable=false,precision=14,scale=2) private BigDecimal remaining=BigDecimal.ZERO;
}
