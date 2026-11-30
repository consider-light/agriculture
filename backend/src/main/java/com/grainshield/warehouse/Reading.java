package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import com.grainshield.entity.SupplyNode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter @Setter @Entity(name="WarehouseReading") @Table(name="wh_reading")
public class Reading extends BaseEntity {
@ManyToOne(optional=false) @JoinColumn(name="room_id",nullable=false) private Room room;
@Column(nullable=false,precision=6,scale=2) private BigDecimal temperature;
@Column(nullable=false,precision=6,scale=2) private BigDecimal humidity;
@Column(nullable=false) private LocalDateTime recordedAt;
@Column(nullable=false,length=50) private String operatorName;
}
