package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public final class BudgetPolicyTest {
    private static int checks;
    private static void eq(Object got,Object want){
        checks++;
        if(!java.util.Objects.equals(got,want))throw new AssertionError("want <"+want+"> got <"+got+">");
    }
    private static BigDecimal rs(String value){return new BigDecimal(value);}
    public static void main(String[] args){
        // Typed limits.
        for(String typed:new String[]{"5000","₹5,000"," 5 000 ","₹ 5,000","5,0,0,0","05000","५०००","5\u00a0000"})eq(BudgetPolicy.parse(typed),5000);
        for(String typed:new String[]{null,"","   ","₹","0","000",","})eq(BudgetPolicy.parse(typed),0);
        for(String typed:new String[]{"abc","-500","50.5","5k","10000001","99999999999999999999","1e3","Rs 500"})eq(BudgetPolicy.parse(typed),-1);
        eq(BudgetPolicy.parse("1"),1);eq(BudgetPolicy.parse("10000000"),BudgetPolicy.MAX);

        // Percentages round down, so a warning never comes early.
        eq(BudgetPolicy.percent(null,5000),0);eq(BudgetPolicy.percent(rs("10"),0),0);eq(BudgetPolicy.percent(rs("0"),5000),0);
        eq(BudgetPolicy.percent(rs("3999.99"),5000),79);eq(BudgetPolicy.percent(rs("4000"),5000),80);
        eq(BudgetPolicy.percent(rs("4999.99"),5000),99);eq(BudgetPolicy.percent(rs("5000"),5000),100);
        eq(BudgetPolicy.percent(rs("10000000"),1),999);
        eq(BudgetPolicy.level(rs("3999.99"),5000),0);eq(BudgetPolicy.level(rs("4000"),5000),80);
        eq(BudgetPolicy.level(rs("4999.99"),5000),80);eq(BudgetPolicy.level(rs("5000"),5000),100);eq(BudgetPolicy.level(rs("9"),0),0);

        // Each warning once per month and limit.
        YearMonth jan=YearMonth.of(2027,1),feb=jan.plusMonths(1);
        eq(BudgetPolicy.due(rs("100"),5000,jan,""),0);eq(BudgetPolicy.due(null,5000,jan,""),0);
        eq(BudgetPolicy.due(rs("4100"),5000,jan,""),80);eq(BudgetPolicy.due(rs("4100"),5000,jan,null),80);
        String near=BudgetPolicy.mark(jan,5000,80),full=BudgetPolicy.mark(jan,5000,100);
        eq(near,"2027-01:5000:80");
        eq(BudgetPolicy.due(rs("4200"),5000,jan,near),0);eq(BudgetPolicy.due(rs("5200"),5000,jan,near),100);
        eq(BudgetPolicy.due(rs("5900"),5000,jan,full),0);
        eq(BudgetPolicy.due(rs("4100"),5000,jan,full),0); // a cancelled order does not bring the first warning back
        eq(BudgetPolicy.due(rs("4100"),5000,feb,full),80);eq(BudgetPolicy.due(rs("5900"),6000,jan,full),80);
        eq(BudgetPolicy.due(rs("5900"),500,jan,near),100);eq(BudgetPolicy.due(rs("5900"),5000,jan,"broken"),100);

        // A cart only counts when it is what crosses the line.
        eq(BudgetPolicy.cartLevel(rs("3900"),rs("50"),5000),0);eq(BudgetPolicy.cartLevel(rs("3900"),rs("100"),5000),80);
        eq(BudgetPolicy.cartLevel(rs("3900"),rs("1100"),5000),100);eq(BudgetPolicy.cartLevel(rs("4100"),rs("100"),5000),0);
        eq(BudgetPolicy.cartLevel(rs("4100"),rs("900"),5000),100);eq(BudgetPolicy.cartLevel(rs("5100"),rs("900"),5000),0);
        eq(BudgetPolicy.cartLevel(rs("0"),rs("5200"),5000),100);
        eq(BudgetPolicy.cartLevel(null,rs("5200"),5000),0);eq(BudgetPolicy.cartLevel(rs("1"),null,5000),0);eq(BudgetPolicy.cartLevel(rs("1"),rs("0"),5000),0);

        // Wording.
        eq(String.join("|",BudgetPolicy.spentNotice(rs("4050"),5000,jan)),"81% of January budget used|₹4,050 spent of ₹5,000 · ₹950 left");
        eq(String.join("|",BudgetPolicy.spentNotice(rs("5240.50"),5000,jan)),"January budget used up|₹5,240.5 spent of ₹5,000 · ₹240.5 over");
        eq(String.join("|",BudgetPolicy.spentNotice(rs("5000"),5000,feb)),"February budget used up|₹5,000 spent of ₹5,000 · limit reached");
        eq(String.join("|",BudgetPolicy.cartNotice(rs("3900"),rs("400"),5000,jan)),"This cart takes you close to your January budget|₹3,900 spent + ₹400 cart = ₹4,300 of ₹5,000");
        eq(String.join("|",BudgetPolicy.cartNotice(rs("4700"),rs("640"),5000,jan)),"This cart goes over your January budget|₹4,700 spent + ₹640 cart = ₹5,340 of ₹5,000");
        eq(String.join("|",BudgetPolicy.cartNotice(rs("4700"),rs("300"),5000,jan)),"This cart uses up your January budget|₹4,700 spent + ₹300 cart = ₹5,000 of ₹5,000");
        eq(BudgetPolicy.status(rs("3240"),5000,LocalDate.of(2027,1,19)),"₹1,760 left · 12 days to go");
        eq(BudgetPolicy.status(rs("5000"),5000,LocalDate.of(2027,1,30)),"Limit reached · 1 day to go");
        eq(BudgetPolicy.status(rs("5240"),5000,LocalDate.of(2027,2,28)),"₹240 over · last day of the month");
        eq(BudgetPolicy.status(rs("0"),15000,LocalDate.of(2027,1,1)),"₹15,000 left · 30 days to go");
        eq(BudgetPolicy.status(null,5000,LocalDate.of(2027,1,1)),"Your spending shows here after the history sync");
        System.out.println("BudgetPolicyTest passed ("+checks+" checks)");
    }
}
