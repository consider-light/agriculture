package com.grainshield.prices;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.*;

@Entity
@Table(name="grain_price_quote",uniqueConstraints=@UniqueConstraint(name="uk_grain_price_natural",columnNames="natural_key"),indexes={@Index(name="ix_grain_price_series_date",columnList="grain_code,provider,price_date"),@Index(name="ix_grain_price_province",columnList="province_code")})
public class PriceQuote {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(name="natural_key",nullable=false,length=64) public String naturalKey;
 @Column(name="grain_code",nullable=false,length=12) public String grainCode;
 @Column(nullable=false,length=16) public String provider;
 @Column(nullable=false,length=24) public String productId;
 @Column(nullable=false,length=100) public String productName;
 @Column(nullable=false,length=100) public String specification;
 @Column(nullable=false,length=80) public String marketKey;
 @Column(nullable=false,length=240) public String marketName;
 @Column(name="province_code",length=6) public String provinceCode;
 @Column(length=40) public String provinceName;
 @Column(name="price_date",nullable=false) public LocalDate priceDate;
 public LocalDate periodStart;
 public LocalDate periodEnd;
 public LocalDate publishedDate;
 @Column(nullable=false,length=16) public String frequency;
 @Column(nullable=false,precision=15,scale=6) public BigDecimal price;
 @Column(nullable=false,precision=15,scale=6) public BigDecimal originalPrice;
 @Column(nullable=false,length=16) public String originalUnit;
 @Column(nullable=false,length=600) public String sourceUrl;
 @Column(nullable=false,length=64) public String responseHash;
 @Column(nullable=false) public Instant firstCapturedAt;
 @Column(nullable=false) public Instant lastCapturedAt;
 @Column(nullable=false) public int revision;
 @Column(length=32) public String acquisition;
}
