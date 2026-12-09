package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.*;
import java.util.*;

/** Pure aggregation of explicitly identified, dated, INR-denominated orders.
 * The server's displayed order amount is not a verified net payment or refund. */
public final class SpendingLedger {
    public static final ZoneId ZONE=ZoneId.of("Asia/Kolkata");
    private static final Locale EN=Locale.ENGLISH;
    private static final Locale IN=new Locale("en","IN");
    private final LinkedHashMap<String,Row> rows=new LinkedHashMap<>();
    public static final class Row {
        public final String id;public final LocalDate date;public final BigDecimal amount;
        private Row(String id,LocalDate date,BigDecimal amount){this.id=id;this.date=date;this.amount=amount;}
    }
    public static final class Totals {
        public final BigDecimal amount;public final int count;
        Totals(BigDecimal amount,int count){this.amount=amount;this.count=count;}
        public String value(){return count==0?"—":money(amount);}
        public String average(){return count==0?"—":money(amount.divide(BigDecimal.valueOf(count),2,RoundingMode.HALF_UP));}
    }
    public static String money(BigDecimal n){
        java.text.NumberFormat fmt=java.text.NumberFormat.getNumberInstance(IN);
        fmt.setMaximumFractionDigits(2);fmt.setMinimumFractionDigits(0);
        return "₹"+fmt.format(n);
    }
    public static String identity(Object o){
        if(!(o instanceof String)&&!(o instanceof Integer)&&!(o instanceof Long))return null;
        String id=String.valueOf(o).trim();
        return id.matches("[A-Za-z0-9_-]{1,128}")&&!id.matches("0+|(?i)null")?id:null;
    }
    public static BigDecimal amount(Object raw){
        if(!(raw instanceof String))return null;
        String v=((String)raw).trim().replace('\u00a0',' ');
        // Reject unlabelled numbers (minor units unknown), discounts, ranges and totals with extra prose.
        if(!v.matches("(?i)(?:₹|INR|Rs\\.?)[ ]*(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{2})*,[0-9]{3}|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]{1,2})?"))return null;
        try{
            BigDecimal a=new BigDecimal(v.replaceFirst("(?i)^(?:₹|INR|Rs\\.?)[ ]*","").replace(",",""));
            return a.signum()>=0&&a.compareTo(new BigDecimal("10000000"))<=0?a:null;
        }catch(NumberFormatException e){return null;}
    }
    public static LocalDate date(Object raw){
        if(!(raw instanceof String))return null;
        String s=((String)raw).trim().replace('\u00a0',' ').replace('\u202f',' ').replaceAll("\\s+"," ");LocalDate d=null;
        try{d=Instant.parse(s).atZone(ZONE).toLocalDate();}catch(DateTimeException ignored){}
        if(d==null)try{d=OffsetDateTime.parse(s).atZoneSameInstant(ZONE).toLocalDate();}catch(DateTimeException ignored){}
        if(d==null)for(String pattern:new String[]{"uuuu-MM-dd","d MMM uuuu","d MMMM uuuu","d MMM, uuuu","d MMMM, uuuu","d MMM uuuu, h:mm a","d MMMM uuuu, h:mm a","d MMM, uuuu, h:mm a","d MMM uuuu 'at' h:mm a","d MMMM uuuu 'at' h:mm a","uuuu-MM-dd HH:mm:ss","d MMMM, uuuu, h:mm a","d MMM, uuuu 'at' h:mm a","d MMMM, uuuu 'at' h:mm a","MMM d, uuuu","MMMM d, uuuu","MMM d, uuuu, h:mm a","MMMM d, uuuu, h:mm a","d MMM uuuu h:mm a","d MMMM uuuu h:mm a","d MMM uuuu, HH:mm","d MMMM uuuu, HH:mm","d MMM uuuu HH:mm","d MMMM uuuu HH:mm","d MMM uuuu, h:mma","d MMMM uuuu, h:mma","d MMM uuuu h:mma","d MMMM uuuu h:mma","d MMM, uuuu h:mm a","d MMMM, uuuu h:mm a","d-MMM-uuuu","d-MMMM-uuuu","EEE, d MMM uuuu","EEE, d MMM uuuu, h:mm a","MMM d uuuu","MMMM d uuuu","MMM d uuuu h:mm a","MMMM d uuuu h:mm a"}){
            try{d=LocalDate.parse(s,new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern).toFormatter(EN).withResolverStyle(ResolverStyle.STRICT));break;}catch(DateTimeException ignored){}
        }
        return d!=null&&d.getYear()>=2013&&!d.isAfter(LocalDate.now(ZONE))?d:null;
    }
    public static Row parse(Object id,Object date,Object amount,Object status){
        String key=identity(id);if(key==null||!(status instanceof String))return null;
        String st=((String)status).trim().toLowerCase(Locale.ROOT);
        if(Arrays.asList("cancelled","canceled","rejected","refunded","payment incomplete","payment failed").contains(st))return new Row(key,null,null);
        if(!"delivered".equals(st)&&!"order delivered".equals(st))return null;
        LocalDate day=date(date);BigDecimal value=amount(amount);
        return day==null||value==null?null:new Row(key,day,value);
    }
    public void clear(){rows.clear();}
    public void merge(Collection<Row> records){for(Row r:records){if(r!=null)rows.put(r.id,r);}}
    public List<Row> delivered(){
        List<Row> out=new ArrayList<>();for(Row r:rows.values())if(r.date!=null&&r.amount!=null)out.add(r);
        out.sort(Comparator.comparing((Row r)->r.date).reversed());return out;
    }
    public static Totals totals(Collection<Row> rows,LocalDate from,LocalDate until){
        BigDecimal sum=BigDecimal.ZERO;int n=0;
        for(Row r:rows)if(r.date!=null&&r.amount!=null&&(from==null||!r.date.isBefore(from))&&(until==null||r.date.isBefore(until))){sum=sum.add(r.amount);n++;}
        return new Totals(sum,n);
    }
}
