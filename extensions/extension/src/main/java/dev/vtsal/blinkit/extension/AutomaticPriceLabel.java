package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Strict, display-only parser. Ambiguous labels are left unchanged. */
public final class AutomaticPriceLabel {
    private static final Pattern QUANTITY = Pattern.compile("^\\s*([0-9]{1,6}(?:\\.[0-9]{1,3})?)\\s*(kg|g|gm|grams?|ml|l|litres?|liters?|pcs?|pieces?)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PRICE = Pattern.compile("^\\s*(?:₹\\s*|Rs\\.?\\s*)?([0-9]{1,8}(?:\\.[0-9]{1,2})?)\\s*$", Pattern.CASE_INSENSITIVE);
    private AutomaticPriceLabel() {}

    private static BigDecimal price(String s) {
        if (s == null) return null;
        Matcher m = PRICE.matcher(s);
        return m.matches() ? new BigDecimal(m.group(1)) : null;
    }

    public static String annotate(String quantity, String selling, String mrp) {
        if (quantity == null || quantity.length() > 40) return quantity;
        Matcher q = QUANTITY.matcher(quantity);
        BigDecimal p = price(selling);
        if (!q.matches() || p == null || p.signum() <= 0) return quantity;
        BigDecimal amount = new BigDecimal(q.group(1));
        if (amount.signum() <= 0) return quantity;
        String u = q.group(2).toLowerCase(Locale.ROOT);
        String base;
        if (u.equals("g") || u.equals("gm") || u.startsWith("gram")) { base = "kg"; amount = amount.movePointLeft(3); }
        else if (u.equals("kg")) base = "kg";
        else if (u.equals("ml")) { base = "L"; amount = amount.movePointLeft(3); }
        else if (u.equals("l") || u.startsWith("lit")) base = "L";
        else base = "pc";
        if (base.equals("pc") && amount.stripTrailingZeros().scale() > 0) return quantity;
        BigDecimal rate = p.divide(amount, 2, RoundingMode.HALF_UP);
        String result = quantity.trim() + " · ₹" + rate.stripTrailingZeros().toPlainString() + "/" + base;
        BigDecimal m = price(mrp);
        if (m != null && m.compareTo(p) > 0) {
            BigDecimal discount = m.subtract(p).multiply(BigDecimal.valueOf(100)).divide(m, 1, RoundingMode.HALF_UP);
            if (discount.signum() > 0) result += " · " + discount.stripTrailingZeros().toPlainString() + "% off";
        }
        return result;
    }
}
