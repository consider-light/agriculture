package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import com.grainshield.entity.SupplyNode;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter @Setter @Entity(name="WarehouseGrain") @Table(name="wh_grain")
public class Grain extends BaseEntity {
@Column(nullable=false,unique=true,length=32) private String code;
@Column(nullable=false,unique=true,length=40) private String name;
@Column(nullable=false,length=10) private String unit="吨";
@Column(length=200) private String remark;
}
