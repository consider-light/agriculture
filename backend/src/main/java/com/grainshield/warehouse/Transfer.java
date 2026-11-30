package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import com.grainshield.entity.SupplyNode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter @Setter @Entity(name="WarehouseTransfer") @Table(name="wh_transfer")
public class Transfer extends BaseEntity {
@Column(nullable=false,unique=true,length=80) private String requestKey;
@Column(nullable=false,unique=true,length=48) private String documentNo;
@ManyToOne(optional=false) @JoinColumn(name="source_room_id",nullable=false) private Room sourceRoom;
@ManyToOne(optional=false) @JoinColumn(name="target_room_id",nullable=false) private Room targetRoom;
@ManyToOne(optional=false) @JoinColumn(name="grain_id",nullable=false) private Grain grain;
@Column(nullable=false,precision=14,scale=2) private BigDecimal quantity;
@Column(nullable=false) private LocalDate businessDate;
@Column(nullable=false,length=50) private String operatorName;
@Column(length=300) private String remark;
}
