package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 还原单：记录还原了哪一笔流水、谁还原、为什么、影响多少，原流水本身不作删除。 */
@Getter @Setter @Entity(name="WarehouseReversal")
@Table(name="wh_reversal", uniqueConstraints=@UniqueConstraint(columnNames={"movement_id"}))
public class Reversal extends BaseEntity {
@Column(nullable=false,unique=true,length=48) private String documentNo;
@ManyToOne(optional=false) @JoinColumn(name="movement_id",nullable=false) private Movement movement;
@Column(nullable=false,length=16) private String direction;
@Column(nullable=false,precision=14,scale=2) private BigDecimal quantity;
@Column(nullable=false,length=300) private String reason;
@Column(nullable=false,length=50) private String operatorName;
@Column(nullable=false) private LocalDate businessDate;
}
