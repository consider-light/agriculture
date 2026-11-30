package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import com.grainshield.entity.SupplyNode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter @Setter @Entity(name="WarehouseBalance") @Table(name="wh_balance",uniqueConstraints=@UniqueConstraint(columnNames={"room_id","grain_id"}))
public class Balance extends BaseEntity {
@ManyToOne(optional=false) @JoinColumn(name="room_id",nullable=false) private Room room;
@ManyToOne(optional=false) @JoinColumn(name="grain_id",nullable=false) private Grain grain;
@Column(nullable=false,precision=14,scale=2) private BigDecimal quantity=BigDecimal.ZERO;
@Column(nullable=false,precision=14,scale=2) private BigDecimal minStock=BigDecimal.ZERO;
}
