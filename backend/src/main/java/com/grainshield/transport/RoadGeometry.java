package com.grainshield.transport;
import com.grainshield.entity.*;import jakarta.persistence.*;import lombok.*;
@Getter @Setter @Entity @Table(name="transport_road")
public class RoadGeometry extends BaseEntity{
 @Column(nullable=false,unique=true,length=32) private String code;
 @Column(nullable=false,length=120) private String name;
 @ManyToOne(optional=false) private SupplyNode sourceNode;
 @ManyToOne(optional=false) private SupplyNode targetNode;
 @Column(nullable=false,columnDefinition="LONGTEXT") private String coordinates;
 private double distanceMeters;private double durationSeconds;
 @Column(length=120) private String dataSource;
 @Column(length=600) private String sourceUrl;
}