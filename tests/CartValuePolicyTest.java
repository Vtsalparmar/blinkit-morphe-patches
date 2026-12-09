import dev.vtsal.blinkit.extension.CartValuePolicy;
import java.math.BigDecimal;

public final class CartValuePolicyTest {
    private static void equal(Object actual, Object expected) {
        if (!java.util.Objects.equals(actual, expected)) throw new AssertionError(actual + " != " + expected);
    }
    public static void main(String[] args) {
        BigDecimal total = CartValuePolicy.line(CartValuePolicy.line(BigDecimal.ZERO, 50), 50);
        equal(CartValuePolicy.title("View cart", total), "View cart · ₹100");
        equal(CartValuePolicy.title("View cart · ₹100", BigDecimal.valueOf(50)), "View cart · ₹50");
        equal(CartValuePolicy.title("View cart · ₹100", null), "View cart");
        equal(CartValuePolicy.title("View Cart", BigDecimal.valueOf(10.25)), "View Cart · ₹10.25");
        equal(CartValuePolicy.title("View cart", BigDecimal.valueOf(0)), "View cart · ₹0");
        equal(CartValuePolicy.title("Checkout", total), "Checkout");
        equal(CartValuePolicy.title("View cart", CartValuePolicy.line(total, Double.NaN)), "View cart");
        equal(CartValuePolicy.title("View cart", CartValuePolicy.line(total, -1)), "View cart");
        equal(CartValuePolicy.title("View cart", CartValuePolicy.line(total, Double.POSITIVE_INFINITY)), "View cart");
        equal(CartValuePolicy.title("View cart", new BigDecimal("10.235")), "View cart · ₹10.24");
        System.out.println("10 live cart value policy cases passed");
    }
}
