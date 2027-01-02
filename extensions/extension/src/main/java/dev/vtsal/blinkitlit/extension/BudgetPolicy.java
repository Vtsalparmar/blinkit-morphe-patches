package dev.vtsal.blinkitlit.extension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;

/** Monthly spending limit in whole rupees: reads the typed amount, decides when a warning is due and
 * words it. Amounts are delivered orders found in the synced history, never a bank statement. */
final class BudgetPolicy {
    static final int NEAR=80,FULL=100,MAX=10000000;
    private BudgetPolicy(){}

    /** Rupees as typed, with or without ₹, commas and spaces. 0 when nothing is entered, -1 when it is not an amount. */
    static int parse(CharSequence typed){
        if(typed==null)return 0;
        long value=0;
        for(int i=0;i<typed.length();i++){
            char c=typed.charAt(i);
            if(c=='₹'||c==','||Character.isWhitespace(c)||c=='\u00a0')continue;
            int digit=Character.digit(c,10);
            if(digit<0)return -1;
            value=value*10+digit;
            if(value>MAX)return -1;
        }
        return (int)value;
    }
    static int percent(BigDecimal spent,int limit){
        if(spent==null||limit<=0||spent.signum()<=0)return 0;
        return spent.multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(limit),0,RoundingMode.DOWN)
            .min(BigDecimal.valueOf(999)).intValue();
    }
    /** 0 while there is room, then NEAR, then FULL. */
    static int level(BigDecimal spent,int limit){
        int used=percent(spent,limit);
        return used>=FULL?FULL:used>=NEAR?NEAR:0;
    }
    /** What to remember once a warning has been seen. */
    static String mark(YearMonth month,int limit,int level){return month+":"+limit+":"+level;}
    /** The warning not given yet, or 0. A new month or a changed limit starts over. */
    static int due(BigDecimal spent,int limit,YearMonth month,String seen){
        int level=level(spent,limit);
        if(level==0||mark(month,limit,FULL).equals(seen)||mark(month,limit,level).equals(seen))return 0;
        return level;
    }
    /** The level this cart would newly reach, or 0. */
    static int cartLevel(BigDecimal spent,BigDecimal cart,int limit){
        if(spent==null||cart==null||cart.signum()<=0)return 0;
        int after=level(spent.add(cart),limit);
        return after>level(spent,limit)?after:0;
    }

    private static String money(BigDecimal value){return SpendingLedger.money(value);}
    static String money(int limit){return money(BigDecimal.valueOf(limit));}
    private static String name(YearMonth month){return month.getMonth().getDisplayName(TextStyle.FULL,Locale.ENGLISH);}
    /** "₹950 left", "₹240 over" or "limit reached". */
    static String room(BigDecimal spent,int limit){
        BigDecimal left=BigDecimal.valueOf(limit).subtract(spent);
        return left.signum()==0?"limit reached":left.signum()>0?money(left)+" left":money(left.negate())+" over";
    }
    static String[] spentNotice(BigDecimal spent,int limit,YearMonth month){
        return new String[]{percent(spent,limit)>=FULL?name(month)+" budget used up":
            percent(spent,limit)+"% of "+name(month)+" budget used",
            money(spent)+" spent of "+money(limit)+" · "+room(spent,limit)};
    }
    static String[] cartNotice(BigDecimal spent,BigDecimal cart,int limit,YearMonth month){
        BigDecimal total=spent.add(cart);
        return new String[]{percent(total,limit)>=FULL?
            total.compareTo(BigDecimal.valueOf(limit))>0?"This cart goes over your "+name(month)+" budget":"This cart uses up your "+name(month)+" budget":
            "This cart takes you close to your "+name(month)+" budget",
            money(spent)+" spent + "+money(cart)+" cart = "+money(total)+" of "+money(limit)};
    }
    /** Second line of the budget card. */
    static String status(BigDecimal spent,int limit,LocalDate today){
        if(spent==null)return "Your spending shows here after the history sync";
        int days=today.lengthOfMonth()-today.getDayOfMonth();
        String room=room(spent,limit);
        return Character.toUpperCase(room.charAt(0))+room.substring(1)+" · "+(days==0?"last day of the month":days==1?"1 day to go":days+" days to go");
    }
}
