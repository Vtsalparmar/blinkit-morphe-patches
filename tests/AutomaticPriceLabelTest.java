import dev.vtsal.blinkit.extension.AutomaticPriceLabel;
public final class AutomaticPriceLabelTest {
    static int n;
    static void eq(String q,String p,String m,String expected) {
        String actual=AutomaticPriceLabel.annotate(q,p,m);
        if(!java.util.Objects.equals(actual,expected)) throw new AssertionError(actual+" != "+expected);
        n++;
    }
    public static void main(String[] args) {
        eq("500 ml","₹30","₹40","500 ml · ₹60/L · 25% off");
        eq("1 L","₹56",null,"1 L · ₹56/L");
        eq("250 g","₹80","₹100","250 g · ₹320/kg · 20% off");
        eq("2 kg","₹130","₹150","2 kg · ₹65/kg · 13.3% off");
        eq("6 pcs","₹60",null,"6 pcs · ₹10/pc");
        eq("1 kg","₹100","₹90","1 kg · ₹100/kg");
        eq("2 x 500 g","₹80","₹100","2 x 500 g");
        eq("500-600 g","₹80",null,"500-600 g");
        eq("500 g","₹80-100",null,"500 g");
        eq("0 g","₹100",null,"0 g");
        eq("500 g","₹0",null,"500 g");
        eq("1 pack","₹50",null,"1 pack");
        eq("1.5 pcs","₹50",null,"1.5 pcs");
        eq("500 g","₹100","invalid","500 g · ₹200/kg");
        eq("500 g","₹100","₹100","500 g · ₹200/kg");
        eq("500 g",null,null,"500 g");
        eq(null,"₹100",null,null);
        System.out.println(n+" automatic label tests passed");
    }
}
