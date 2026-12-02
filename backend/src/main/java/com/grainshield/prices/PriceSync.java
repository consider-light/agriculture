package com.grainshield.prices;
import jakarta.persistence.*;
import java.time.Instant;
@Entity @Table(name="grain_price_sync")
public class PriceSync{
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public Instant startedAt;
 public Instant finishedAt;
 @Column(nullable=false,length=16) public String status;
 public int received;
 public int inserted;
 public int updated;
 public int unchanged;
 @Column(length=4000) public String detail;
}
