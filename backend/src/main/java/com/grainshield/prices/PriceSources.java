package com.grainshield.prices;

import com.fasterxml.jackson.databind.*;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.math.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Public website adapters. No login/captcha endpoints or fabricated observations. */
@Component
public class PriceSources {
 public static final String PFSC="https://pfsc.agri.cn";
 public static final String NBS_INDEX="https://www.stats.gov.cn/sj/zxfb/";
 static final List<String> NBS_BOOTSTRAP=List.of(
  "https://www.stats.gov.cn/sj/zxfb/202611/t20261123_1965935.html",
  "https://www.stats.gov.cn/sj/zxfb/202611/t20261113_1965820.html",
  "https://www.stats.gov.cn/sj/zxfbhjd/202611/t20261103_1965738.html",
  "https://www.stats.gov.cn/sj/zxfbhjd/202610/t20261023_1965679.html",
  "https://www.stats.gov.cn/sj/zxfbhjd/202610/t20261008_1965465.html",
  "https://www.stats.gov.cn/sj/zxfbhjd/202609/t20260923_1965403.html");
 public record Spec(String grain,String id,String name,String detail){}
 static final List<Spec> PFSC_SPECS=List.of(new Spec("PADDY","1444","早籼稻","稻谷子类：早籼稻"),new Spec("WHEAT","1","小麦","官网小麦目录品种"),new Spec("CORN","9","玉米","批发目录玉米，非鲜食玉米"),new Spec("RICE","6","大米","批发目录大米"));
 public record Market(String id,String name,String provinceCode,String provinceName){}
 public record Batch(List<PriceQuote> quotes,List<String> issues,int catalogueMarkets){}
 private final ObjectMapper json;
 private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
 private volatile byte[] publicFormatKey;
 private volatile Instant keyAt=Instant.EPOCH;
 public PriceSources(ObjectMapper json){this.json=json;}
 protected String download(String url,boolean post)throws Exception{
  URI u=URI.create(url);
  if(!"https".equals(u.getScheme())||!Set.of("pfsc.agri.cn","www.stats.gov.cn").contains(u.getHost())||u.getUserInfo()!=null)throw new IllegalArgumentException("非允许的官方来源地址");
  var b=HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(20)).header("User-Agent","GrainShield-PriceMonitor/1.0").header("Accept","application/json,text/html");
  if(post)b.POST(HttpRequest.BodyPublishers.noBody());else b.GET();
  var r=http.send(b.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  if(r.statusCode()!=200)throw new IllegalStateException("官方来源 HTTP "+r.statusCode());
  if(r.body().length()>8_000_000)throw new IllegalStateException("来源响应过大");
  return r.body();
 }
 private byte[] formatKey()throws Exception{
  if(publicFormatKey!=null&&Duration.between(keyAt,Instant.now()).toHours()<24)return publicFormatKey;
  String home=download(PFSC+"/",false);
  var m=Pattern.compile("<script[^>]*src=[\"']([^\"']*js/app\\.[A-Za-z0-9]+\\.js)[\"']",Pattern.CASE_INSENSITIVE).matcher(home);
  if(!m.find())throw new IllegalStateException("官网图表响应格式已变化：未找到公开应用脚本");
  URI script=URI.create(PFSC+"/").resolve(m.group(1));
  if(!PFSC.equals(script.getScheme()+"://"+script.getHost()))throw new IllegalStateException("公开脚本来源不匹配");
  String code=download(script.toString(),false);
  var k=Pattern.compile("decryptAes=e=>.{0,180}?Utf8\\.parse\\(\"([^\"]+)\"\\)").matcher(code);
  if(!k.find())throw new IllegalStateException("官网公开响应编码已变化，需适配后再采集");
  byte[] bytes=k.group(1).getBytes(StandardCharsets.UTF_8);
  if(!Set.of(16,24,32).contains(bytes.length))throw new IllegalStateException("公开响应编码长度异常");
  publicFormatKey=bytes;keyAt=Instant.now();return bytes;
 }
 JsonNode decode(JsonNode value)throws Exception{
  if(value==null||value.isNull())return null;
  if(value.isObject())return value;
  String encoded=value.asText();
  if(encoded.length()<17)throw new IllegalStateException("官方图表数据格式不完整");
  var cipher=Cipher.getInstance("AES/CBC/PKCS5Padding");
  cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(formatKey(),"AES"),new IvParameterSpec(encoded.substring(0,16).getBytes(StandardCharsets.UTF_8)));
  return json.readTree(cipher.doFinal(Base64.getDecoder().decode(encoded.substring(16))));
 }
 public Batch collect(Set<String> knownNbsUrls){
  var quotes=new ArrayList<PriceQuote>();var issues=new ArrayList<String>();int marketCount=0;
  try{
   JsonNode catalogue=json.readTree(download(PFSC+"/price_portal/sys-user-relation/getVarietiesTree",false));
   if(catalogue.path("code").asInt()!=200)throw new IllegalStateException("官方品种目录暂不可用");
   Map<String,JsonNode> products=new HashMap<>();walkProducts(catalogue,products);
   Map<String,Market> markets=new HashMap<>();
   try{JsonNode region=json.readTree(download(PFSC+"/price_portal/sys-user-relation/getTreeByProvinceName",false));if(region.path("code").asInt()!=200)throw new IllegalStateException();walkMarkets(region,null,null,markets);marketCount=(int)markets.values().stream().map(Market::id).distinct().count();}catch(Exception e){issues.add("市场地区目录不可用，未识别地区不参与地图统计");}
   for(Spec spec:PFSC_SPECS){
    try{
     JsonNode meta=products.get(spec.id());
     if(meta==null||!spec.name().equals(meta.path("varietyName").asText())||!"元/公斤".equals(meta.path("meteringUnit").asText()))throw new IllegalStateException("品种编号或计价单位已变化");
     JsonNode response=json.readTree(download(PFSC+"/price_portal/index/getMarketReportPriceChart?varietyID="+spec.id(),true));
     if(!Set.of(0,200).contains(response.path("code").asInt(-1)))throw new IllegalStateException("来源返回 "+response.path("code").asText()+"，未绕过网站验证");
     JsonNode data=decode(response.get("data"));
     if(data==null){issues.add(spec.name()+"：本次无日度市场报价");continue;}
     quotes.addAll(parsePfsc(spec,data,markets));
    }catch(Exception e){issues.add(spec.name()+"："+safe(e));}
   }
  }catch(Exception e){issues.add("农业农村部日价连接失败："+safe(e));}
  LinkedHashSet<String> links=new LinkedHashSet<>();
  try{
   String index=download(NBS_INDEX,false);
   var a=Pattern.compile("<a\\b[^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(index);
   while(a.find()){if(text(a.group(2)).contains("流通领域重要生产资料市场价格")){URI uri=URI.create(NBS_INDEX).resolve(a.group(1));if("www.stats.gov.cn".equals(uri.getHost())&&uri.getPath().endsWith(".html"))links.add(uri.toString());if(links.size()>=6)break;}}
  }catch(Exception e){issues.add("国家统计局目录暂不可用，检查已验证的公告地址");}
  if(knownNbsUrls.isEmpty())links.addAll(NBS_BOOTSTRAP);
  int recent=0;
  for(String url:links){
   if(recent++>=2&&knownNbsUrls.contains(url))continue;
   try{quotes.addAll(parseNbs(download(url,false),url));}catch(Exception e){issues.add("国家统计局公告解析失败："+safe(e));}
  }
  if(links.isEmpty())issues.add("未发现新的国家统计局价格公告");
  return new Batch(quotes,issues,marketCount);
 }
 static void walkProducts(JsonNode node,Map<String,JsonNode> found){
  if(node==null)return;
  if(node.isObject()){if(node.hasNonNull("id")&&node.hasNonNull("varietyName"))found.put(node.path("id").asText(),node);for(String k:List.of("content","children","attributelist"))walkProducts(node.get(k),found);}
  else if(node.isArray())node.forEach(n->walkProducts(n,found));
 }
 static void walkMarkets(JsonNode node,String code,String province,Map<String,Market> found){
  if(node==null)return;
  if(node.isArray()){for(JsonNode n:node)walkMarkets(n,code,province,found);return;}
  if(!node.isObject())return;
  String ownCode=node.path("code").asText("");
  if(ownCode.matches("\\d{2}0000")&&node.hasNonNull("label")){code=ownCode;province=node.get("label").asText();}
  if(code!=null&&node.hasNonNull("id")&&!node.path("id").asText().equals(code)&&node.hasNonNull("label")&&node.path("children").size()==0){String name=node.get("label").asText();found.put(normalize(name),new Market(node.get("id").asText(),name,code,province));}
  for(String k:List.of("content","children"))walkMarkets(node.get(k),code,province,found);
 }
 static List<PriceQuote> parsePfsc(Spec spec,JsonNode data,Map<String,Market> markets){
  LocalDate date=LocalDate.parse(data.path("date").asText());
  if(date.isAfter(LocalDate.now(ZoneId.of("Asia/Shanghai"))))throw new IllegalArgumentException("来源日期在未来");
  JsonNode names=data.get("x"),prices=data.get("y");
  if(names==null||prices==null||!names.isArray()||!prices.isArray()||names.size()!=prices.size())throw new IllegalArgumentException("市场与价格数组长度不一致");
  Map<String,PriceQuote> rows=new LinkedHashMap<>();
  for(int i=0;i<names.size();i++){
   String name=names.get(i).asText("").strip();if(name.isEmpty())throw new IllegalArgumentException("市场名称为空");
   BigDecimal price;
   try{price=new BigDecimal(prices.get(i).asText());}catch(Exception e){throw new IllegalArgumentException("非数值市场报价");}
   if(price.signum()<=0)continue;
   PriceQuote q=quote(spec.grain(),"PFSC",spec.id(),spec.name(),spec.detail(),date,price,"元/公斤",PFSC+"/price_portal/index/getMarketReportPriceChart?varietyID="+spec.id(),hash(data.toString()));
   Market m=markets.get(normalize(name));q.marketName=name;q.marketKey=m==null?hash(normalize(name)):m.id();
   if(m!=null){q.provinceCode=m.provinceCode();q.provinceName=m.provinceName();}
   q.periodStart=date;q.periodEnd=date;q.frequency="DAILY";finishKey(q);
   var old=rows.putIfAbsent(q.naturalKey,q);if(old!=null&&old.price.compareTo(q.price)!=0)throw new IllegalArgumentException("同市场同日出现冲突报价");
  }
  return new ArrayList<>(rows.values());
 }
 static List<PriceQuote> parseNbs(String html,String url){
  var period=Pattern.compile("(20\\d{2})年(\\d{1,2})月([上中下])旬流通领域重要生产资料市场价格").matcher(text(html));
  if(!period.find())throw new IllegalArgumentException("公告统计周期不明确");
  YearMonth ym=YearMonth.of(Integer.parseInt(period.group(1)),Integer.parseInt(period.group(2)));
  String ten=period.group(3);LocalDate start=ym.atDay(ten.equals("上")?1:ten.equals("中")?11:21),end=ten.equals("上")?ym.atDay(10):ten.equals("中")?ym.atDay(20):ym.atEndOfMonth();
  if(end.isAfter(LocalDate.now(ZoneId.of("Asia/Shanghai"))))throw new IllegalArgumentException("公告统计期在未来");
  var published=Pattern.compile("/t(\\d{8})_").matcher(url);LocalDate released=published.find()?LocalDate.parse(published.group(1),java.time.format.DateTimeFormatter.BASIC_ISO_DATE):null;
  Map<String,PriceQuote> rows=new LinkedHashMap<>();
  var trs=Pattern.compile("<tr\\b[^>]*>(.*?)</tr>",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(html);
  while(trs.find()){
   var td=Pattern.compile("<t[dh]\\b[^>]*>(.*?)</t[dh]>",Pattern.CASE_INSENSITIVE|Pattern.DOTALL).matcher(trs.group(1));var cells=new ArrayList<String>();while(td.find())cells.add(text(td.group(1)));
   if(cells.size()<3||!"吨".equals(cells.get(1)))continue;
   String product=cells.get(0),grain=product.startsWith("小麦")?"WHEAT":product.startsWith("玉米")?"CORN":product.startsWith("稻米")?"RICE":null;
   if(grain==null)continue;
   BigDecimal original=new BigDecimal(cells.get(2).replace(",",""));if(original.signum()<=0)throw new IllegalArgumentException("官方旬价非正数");
   PriceQuote q=quote(grain,"NBS",grain+"_TEN_DAY",product,product,end,original,"元/吨",url,hash(html));q.price=original.divide(BigDecimal.valueOf(1000),6,RoundingMode.HALF_UP);q.marketKey="NATIONAL";q.marketName="全国流通领域监测";q.periodStart=start;q.periodEnd=end;q.publishedDate=released;q.frequency="TEN_DAY";finishKey(q);
   PriceQuote old=rows.putIfAbsent(q.naturalKey,q);if(old!=null&&old.price.compareTo(q.price)!=0)throw new IllegalArgumentException("同一公告包含不一致价格");
  }
  if(rows.size()!=3)throw new IllegalArgumentException("公告未解析到三类原粮及稻米价格");return new ArrayList<>(rows.values());
 }
 static PriceQuote quote(String grain,String provider,String productId,String name,String spec,LocalDate date,BigDecimal value,String unit,String url,String responseHash){
  PriceQuote q=new PriceQuote();q.grainCode=grain;q.provider=provider;q.productId=productId;q.productName=name;q.specification=spec;q.priceDate=date;q.price=value;q.originalPrice=value;q.originalUnit=unit;q.sourceUrl=url;q.responseHash=responseHash;return q;
 }
 static void finishKey(PriceQuote q){q.naturalKey=hash(q.provider+":"+q.productId+":"+q.marketKey+":"+q.priceDate);}
 static String normalize(String s){return s.replaceAll("\\s+","").replace('（','(').replace('）',')');}
 static String text(String s){return s.replaceAll("(?is)<script\\b.*?</script>"," ").replaceAll("(?s)<[^>]+>"," ").replaceAll("&(?:nbsp|ensp|emsp);"," ").replace("&amp;","&").replaceAll("[\\s\\u00a0\\u3000]+","").strip();}
 static String hash(String s){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
 static String safe(Exception e){String s=e.getMessage();return s==null?e.getClass().getSimpleName():s.substring(0,Math.min(s.length(),150));}
}
