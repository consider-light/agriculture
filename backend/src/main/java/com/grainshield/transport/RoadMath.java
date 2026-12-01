package com.grainshield.transport;
import java.util.*;
public final class RoadMath{
 private RoadMath(){}
 public record Point(double longitude,double latitude,double bearing){}
 public static double distance(double[] a,double[] b){
  double p=Math.toRadians(b[1]-a[1]),q=Math.toRadians(b[0]-a[0]);
  double x=Math.sin(p/2)*Math.sin(p/2)+Math.cos(Math.toRadians(a[1]))*Math.cos(Math.toRadians(b[1]))*Math.sin(q/2)*Math.sin(q/2);
  return 6371008.8*2*Math.asin(Math.min(1,Math.sqrt(x)));
 }
 public static double[] cumulative(List<double[]> points){
  if(points.size()<2)throw new IllegalArgumentException("道路至少需要两个点");
  double[] sums=new double[points.size()];for(int i=1;i<sums.length;i++)sums[i]=sums[i-1]+distance(points.get(i-1),points.get(i));
  if(sums[sums.length-1]<=0)throw new IllegalArgumentException("道路长度必须大于零");return sums;
 }
 public static Point at(List<double[]> p,double[] cumulative,double progress){
  if(!Double.isFinite(progress))throw new IllegalArgumentException("进度无效");
  double target=Math.max(0,Math.min(1,progress))*cumulative[cumulative.length-1];
  int n=Arrays.binarySearch(cumulative,target);int hi=n>=0?Math.min(n+1,p.size()-1):Math.min(-n-1,p.size()-1);hi=Math.max(1,hi);
  double[] a=p.get(hi-1),b=p.get(hi);double length=cumulative[hi]-cumulative[hi-1];double t=length==0?0:(target-cumulative[hi-1])/length;
  double lon=a[0]+(b[0]-a[0])*t,lat=a[1]+(b[1]-a[1])*t;
  double dl=Math.toRadians(b[0]-a[0]),y=Math.sin(dl)*Math.cos(Math.toRadians(b[1])),x=Math.cos(Math.toRadians(a[1]))*Math.sin(Math.toRadians(b[1]))-Math.sin(Math.toRadians(a[1]))*Math.cos(Math.toRadians(b[1]))*Math.cos(dl);
  return new Point(lon,lat,(Math.toDegrees(Math.atan2(y,x))+360)%360);
 }
 public static double advance(double progress,double speedKmh,double seconds,double scale,double meters){
  if(!Double.isFinite(speedKmh)||!Double.isFinite(seconds)||!Double.isFinite(scale)||meters<=0||speedKmh<0||seconds<0||scale<=0)throw new IllegalArgumentException("仿真参数无效");
  return Math.min(1,Math.max(0,progress)+speedKmh/3.6*seconds*scale/meters);
 }
}