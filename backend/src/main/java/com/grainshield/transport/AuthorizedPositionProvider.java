package com.grainshield.transport;
import java.time.Instant;import java.util.Optional;
/** Extension point for a future explicitly authorized GPS adapter. No provider is configured by default. */
public interface AuthorizedPositionProvider{
 record Position(double longitude,double latitude,double speedKmh,double bearing,Instant observedAt,String authorizedSourceId){}
 Optional<Position> positionFor(String vehicleCode);
}