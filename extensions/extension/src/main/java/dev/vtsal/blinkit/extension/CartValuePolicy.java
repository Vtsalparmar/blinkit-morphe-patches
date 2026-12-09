package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/** Pure formatting and scoping policy; never invent a missing amount. */
public final class CartValuePolicy {
    private static final Pattern TITLE = Pattern.compile("(?i)^View cart(?: · ₹[0-9]+(?:\\.[0-9]{1,2})?)?$");
    private CartValuePolicy() {}
    public static boolean isTitle(String value) {
        return value != null && TITLE.matcher(value).matches();
    }
    public static String stockTitle(String value) {
        if (!isTitle(value)) return value;
        int i = value.indexOf(" · ₹");
        return i < 0 ? value : value.substring(0, i);
    }
    public static BigDecimal line(BigDecimal total, double amount) {
        if (total == null || Double.isNaN(amount) || Double.isInfinite(amount) || amount < 0) return null;
        return total.add(BigDecimal.valueOf(amount));
    }
    public static String title(String stock, BigDecimal amount) {
        if (!isTitle(stock)) return stock;
        String base = stockTitle(stock);
        if (amount == null || amount.signum() < 0) return base;
        return base + " · ₹" + amount.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
