package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import com.grainshield.entity.SupplyNode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter @Setter @Entity(name="WarehouseMovement") @Table(name="wh_movement")
public class Movement extends BaseEntity {
@Column(nullable=false,unique=true,length=96) private String requestKey;
@Column(nullable=false,unique=true,length=48) private String documentNo;
@ManyToOne(optional=false) @JoinColumn(name="room_id",nullable=false) private Room room;
@ManyToOne(optional=false) @JoinColumn(name="grain_id",nullable=false) private Grain grain;
@Column(nullable=false,length=24) private String direction;
@Column(nullable=false,precision=14,scale=2) private BigDecimal delta;
@Column(nullable=false) private LocalDate businessDate;
@Column(nullable=false,length=50) private String operatorName;
@Column(length=1000) private String batchDetails;
@Column(length=300) private String remark;
}
