package com.grainshield.transport;
import org.junit.jupiter.api.Test;import java.util.*;import static org.junit.jupiter.api.Assertions.*;
class RoadMathTests{
 @Test void distanceAndBounds(){var p=List.of(new double[]{114,30},new double[]{114.01,30},new double[]{114.01,30.01});var c=RoadMath.cumulative(p);assertTrue(c[2]>c[1]&&c[1]>900);assertEquals(114,RoadMath.at(p,c,-2).longitude(),1e-9);assertEquals(30.01,RoadMath.at(p,c,2).latitude(),1e-9);}
 @Test void interpolationStaysOnPolyline(){var p=List.of(new double[]{114,30},new double[]{114.01,30},new double[]{114.01,30.01});var c=RoadMath.cumulative(p);for(int i=0;i<=100;i++){var at=RoadMath.at(p,c,i/100d);assertTrue(Math.abs(at.latitude()-30)<1e-8||Math.abs(at.longitude()-114.01)<1e-8);}}
 @Test void headingAndZeroSegments(){var p=List.of(new double[]{114,30},new double[]{114,30},new double[]{114.01,30});var c=RoadMath.cumulative(p);assertEquals(90,RoadMath.at(p,c,.5).bearing(),.01);assertThrows(IllegalArgumentException.class,()->RoadMath.cumulative(List.of(new double[]{1,1},new double[]{1,1})));}
 @Test void advanceAndValidation(){assertEquals(.3,RoadMath.advance(.1,36,2,10,1000),1e-9);assertEquals(1,RoadMath.advance(.99,36,2,10,100),1e-9);assertThrows(IllegalArgumentException.class,()->RoadMath.advance(0,Double.NaN,1,1,10));assertThrows(IllegalArgumentException.class,()->RoadMath.advance(0,30,-1,1,10));}
}