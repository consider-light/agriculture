package com.grainshield.transport;
import com.grainshield.entity.*;import jakarta.persistence.*;import lombok.*;import java.time.*;
@Getter @Setter @Entity @Table(name="transport_task")
public class TransportTask extends BaseEntity{
 @Column(nullable=false,unique=true,length=48) private String code;
 @Column(nullable=false,length=48) private String orderNo;
 @ManyToOne(optional=false) private RoadGeometry road;
 @ManyToOne(optional=false) private Vehicle vehicle;
 @Column(nullable=false,length=40) private String grainType;
 private double quantity;private double speedKmh;private double progress;private double longitude;private double latitude;private double bearing;
 @Column(nullable=false,length=24) private String status;
 @Column(nullable=false,length=24) private String dataSource="SIMULATED";
 private boolean currentRun;private boolean signedOff;private double phaseSeconds;
 private LocalDate businessDate;private Instant positionAt;private Instant eta;
 @Column(length=100) private String exceptionType;
}