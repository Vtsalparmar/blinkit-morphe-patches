import dev.vtsal.blinkit.extension.ShoppingCalculator;
import java.math.BigDecimal;

public class ShoppingCalculatorTest {
    static int count;
    static BigDecimal n(String s) { return new BigDecimal(s); }
    static void eq(BigDecimal actual,String expected) {
        check(actual.compareTo(n(expected))==0);
    }
    static void check(boolean b) { if(!b) throw new AssertionError("Check "+(count+1)); count++; }
    static void rejects(Runnable f) { try { f.run(); } catch (IllegalArgumentException e) { count++; return; } throw new AssertionError("Expected invalid input"); }
    public static void main(String[] args) {
        eq(ShoppingCalculator.unitPrice(n("30"),n("500"),"ml"),"60");
        eq(ShoppingCalculator.unitPrice(n("56"),n("1"),"L"),"56");
        eq(ShoppingCalculator.unitPrice(n("80"),n("250"),"g"),"320");
        eq(ShoppingCalculator.unitPrice(n("50"),n("5"),"piece"),"10");
        check(ShoppingCalculator.compare(n("30"),n("500"),"ml",n("56"),n("1"),"L")>0);
        check(ShoppingCalculator.compare(n("30"),n("500"),"g",n("60"),n("1"),"kg")==0);
        check(ShoppingCalculator.compare(n("1"),n("100"),"kg",n("1"),n("101"),"kg")>0);
        rejects(()->ShoppingCalculator.compare(n("1"),n("1"),"kg",n("1"),n("1"),"L"));
        rejects(()->ShoppingCalculator.unitPrice(n("2"),n("0"),"g"));
        rejects(()->ShoppingCalculator.unitPrice(n("-2"),n("1"),"g"));
        eq(ShoppingCalculator.discount(n("200"),n("150")),"25");
        eq(ShoppingCalculator.discount(n("100"),n("120")),"-20");
        rejects(()->ShoppingCalculator.discount(n("0"),n("1")));
        eq(ShoppingCalculator.remaining(n("1000"),n("850")),"150");
        eq(ShoppingCalculator.remaining(n("100"),n("120")),"-20");
        eq(ShoppingCalculator.priceChange(n("100"),n("80")),"-20");
        eq(ShoppingCalculator.priceChange(n("100"),n("125")),"25");
        eq(ShoppingCalculator.number(" 125.50 "),"125.50");
        rejects(()->ShoppingCalculator.number(""));
        rejects(()->ShoppingCalculator.number("1e99"));
        rejects(()->ShoppingCalculator.number("-2"));
        System.out.println(count+" shopping calculator tests passed");
    }
}
