package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import com.grainshield.entity.SupplyNode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter @Setter @Entity(name="WarehouseRoom") @Table(name="wh_room")
public class Room extends BaseEntity {
@Column(nullable=false,unique=true,length=32) private String code;
@Column(nullable=false,length=64) private String name;
@ManyToOne(optional=false) @JoinColumn(name="warehouse_id",nullable=false) private SupplyNode warehouse;
@Column(nullable=false,precision=14,scale=2) private BigDecimal capacity;
@Column(nullable=false,precision=6,scale=2) private BigDecimal maxTemperature=new BigDecimal("30");
@Column(nullable=false,precision=6,scale=2) private BigDecimal maxHumidity=new BigDecimal("75");
}
