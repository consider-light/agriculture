package com.grainshield.transport;
import jakarta.persistence.*;import lombok.*;import java.time.*;
@Getter @Setter @Entity @Table(name="transport_control")
public class SimulationControl{
 @Id private String id="WUHAN";
 private boolean playing=true;private double timeScale=20;private Instant lastTick;
}