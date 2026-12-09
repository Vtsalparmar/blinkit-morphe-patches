package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/** Interpret only explicit, unambiguous values from a single order card.
 * Never infer an order ID from a product, cart, image or arbitrary number.
 * Dates are those displayed in native history, not verified settlement dates. */
public final class OrderCardPolicy {
    private static final Pattern DETAIL=Pattern.compile("/order_details/([0-9]{1,20})");
    private static final Pattern DELIVERED=Pattern.compile("(?i)^(?:order )?delivered(?: successfully| in [0-9]{1,4} (?:min|mins|minute|minutes|hr|hrs|hour|hours))?$");
    private static final Pattern EXCLUDED=Pattern.compile("(?i)^(?:order |payment )?(?:cancelled|canceled|rejected|refunded|failed|incomplete|returned)(?: successfully)?$");
    private static final Pattern DATED_STATUS=Pattern.compile("(?i)^(?:order )?(delivered|cancelled|canceled|refunded|returned) on (.+)$");
    private static final Pattern DATE_PREFIX=Pattern.compile("(?i)^(?:ordered on|placed on|order placed on|order date|date)\\s*:?\\s+(.+)$");
    private static final Pattern AMOUNT_PREFIX=Pattern.compile("(?i)^(?:order total|order amount|total amount|total paid|amount paid|total)\\s*:?\\s+(.+)$");
    private OrderCardPolicy(){}
    public static String detailId(Object raw){
        if(!(raw instanceof String)||((String)raw).length()>4096)return null;
        try{
            URI u=new URI((String)raw);
            if(!"grofers".equals(u.getScheme())||!"widgetized".equals(u.getRawAuthority())||u.getUserInfo()!=null||u.getFragment()!=null)return null;
            Matcher m=DETAIL.matcher(u.getRawPath());
            return m.matches()?SpendingLedger.identity(m.group(1)):null;
        }catch(Exception e){return null;}
    }
    public static final class Evidence{
        private final Set<String> ids=new HashSet<>();
        private final Set<BigDecimal> amounts=new HashSet<>();
        private final Set<LocalDate> dates=new HashSet<>();
        private boolean delivered,excluded,ambiguous;
        public void id(Object raw){String i=SpendingLedger.identity(raw);if(i!=null)ids.add(i);}
        public void action(Object raw){String i=detailId(raw);if(i!=null)ids.add(i);}
        public boolean hasId(){return !ids.isEmpty();}
        public void reject(){ambiguous=true;}
        public void text(Object raw){
            if(!(raw instanceof String)||((String)raw).length()>512)return;
            String s=((String)raw).replace('\u00a0',' ').trim();
            // Only simple markdown around a whole field. Do not remove
            // strikethrough or turn a discount/product description into money.
            for(String mark:new String[]{"**","__"})if(s.startsWith(mark)&&s.endsWith(mark)&&s.length()>4)s=s.substring(2,s.length()-2).trim();
            for(String part:s.split("[\\n\\r•·|]"))single(part.trim());
        }
        private void single(String s){
            if(s.isEmpty())return;
            if(DELIVERED.matcher(s).matches()){delivered=true;return;}
            if(EXCLUDED.matcher(s).matches()){excluded=true;return;}
            Matcher status=DATED_STATUS.matcher(s);
            if(status.matches()){
                if("delivered".equalsIgnoreCase(status.group(1)))delivered=true;else excluded=true;
                LocalDate day=SpendingLedger.date(status.group(2));if(day!=null)dates.add(day);
                return;
            }
            // Do not count a card with an explicit pending/partial-return status,
            // even when another field still contains an older delivered label.
            if(s.matches("(?i)^(?:order )?(?:partially refunded|partially returned|partially cancelled|partially canceled|out for delivery|in progress|payment pending|refund pending|refund initiated|return requested)$")){ambiguous=true;return;}
            Matcher date=DATE_PREFIX.matcher(s);
            LocalDate d=SpendingLedger.date(date.matches()?date.group(1):s);
            if(d!=null){dates.add(d);return;}
            Matcher amount=AMOUNT_PREFIX.matcher(s);
            BigDecimal v=SpendingLedger.amount(amount.matches()?amount.group(1):s);
            if(v!=null)amounts.add(v.stripTrailingZeros());
        }
        public SpendingLedger.Row row(){
            if(ambiguous||ids.size()!=1||delivered&&excluded)return null;
            String id=ids.iterator().next();
            if(excluded)return SpendingLedger.parse(id,null,null,"Cancelled");
            if(!delivered||dates.size()!=1||amounts.size()!=1)return null;
            return SpendingLedger.parse(id,dates.iterator().next().toString(),"INR "+amounts.iterator().next().toPlainString(),"Delivered");
        }
        // Counts/booleans only; never return raw IDs, prices, dates or text.
        public String shape(){
            return "id="+size(ids.size())+" date="+size(dates.size())+" amount="+size(amounts.size())+
                " delivered="+delivered+" excluded="+excluded+" ambiguous="+ambiguous;
        }
        private static String size(int n){return n>1?"multiple":String.valueOf(n);}
    }
}
