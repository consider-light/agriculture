package com.grainshield.warehouse;
import com.grainshield.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

/** 流水的批次明细行：把原先只写在文本里的批次拆分结构化，供精确还原使用。 */
@Getter @Setter @Entity(name="WarehouseMovementLine")
@Table(name="wh_movement_line", indexes=@Index(name="idx_movement_line_batch", columnList="batch_id"))
public class MovementLine extends BaseEntity {
@ManyToOne(optional=false) @JoinColumn(name="movement_id",nullable=false) private Movement movement;
@ManyToOne(optional=false) @JoinColumn(name="batch_id",nullable=false) private Batch batch;
@Column(nullable=false,precision=14,scale=2) private BigDecimal quantity;
}
