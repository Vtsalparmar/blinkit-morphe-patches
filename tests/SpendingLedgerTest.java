import dev.vtsal.blinkit.extension.SpendingLedger;
import java.time.LocalDate;
import java.util.*;
import java.math.BigDecimal;
public final class SpendingLedgerTest{
    static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args){
        SpendingLedger l=new SpendingLedger();
        var a=SpendingLedger.parse("123","2025-11-12","₹1,234.50","Delivered");
        var b=SpendingLedger.parse("456","13 Nov 2025","INR 50","Order delivered");
        check(a!=null&&b!=null);
        l.merge(Arrays.asList(a,b,a));
        var t=SpendingLedger.totals(l.delivered(),LocalDate.of(2025,11,1),LocalDate.of(2025,12,1));
        check(t.count==2&&t.amount.compareTo(new BigDecimal("1284.50"))==0);
        l.merge(Arrays.asList(SpendingLedger.parse("123",null,null,"Cancelled")));
        check(l.delivered().size()==1);
        check(SpendingLedger.parse("8","13 Nov 2025","₹50","Placed")==null);
        check(SpendingLedger.parse("8","13 Nov","₹50","Delivered")==null);
        check(SpendingLedger.parse("8","2025-02-30","₹50","Delivered")==null);
        check(SpendingLedger.parse("8","2025-02-28","5000","Delivered")==null);
        check(SpendingLedger.amount("₹50 saved")==null);
        check(SpendingLedger.amount("₹1,23,456.78").compareTo(new BigDecimal("123456.78"))==0);
        check(SpendingLedger.amount("₹0")!=null);
        check(SpendingLedger.amount("₹-1")==null);
        check(SpendingLedger.amount("₹1,2,3")==null);
        check(SpendingLedger.date("2025-11-12T20:00:00Z").equals(LocalDate.of(2025,11,13)));
        check(SpendingLedger.totals(l.delivered(),LocalDate.of(2025,12,1),null).value().equals("—"));
        check(SpendingLedger.identity("0")==null);
        l.clear();check(l.delivered().isEmpty());
        System.out.println("16 spending-ledger parsing, cancellation, duplicate and period cases passed");
    }
}
