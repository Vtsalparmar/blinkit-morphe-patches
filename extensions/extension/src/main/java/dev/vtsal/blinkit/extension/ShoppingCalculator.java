package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Pure local calculations; never modifies product, cart or payment values. */
public final class ShoppingCalculator {
    private ShoppingCalculator() {}
    public static BigDecimal number(String input) {
        String value = input.trim();
        if (!value.matches("[0-9]{1,9}(\\.[0-9]{1,4})?")) throw new IllegalArgumentException("Enter a non-negative number (e.g. 125.50).");
        return new BigDecimal(value);
    }
    public static String group(String unit) {
        switch (unit) {
            case "g": case "kg": return "kg";
            case "ml": case "L": return "L";
            case "piece": return "piece";
            default: throw new IllegalArgumentException("Unknown unit.");
        }
    }
    private static BigDecimal quantityInBase(BigDecimal quantity, String unit) {
        group(unit);
        if (quantity.signum() <= 0) throw new IllegalArgumentException("Quantity must be greater than zero.");
        return ("g".equals(unit) || "ml".equals(unit)) ? quantity.movePointLeft(3) : quantity;
    }
    public static BigDecimal unitPrice(BigDecimal price, BigDecimal quantity, String unit) {
        if (price.signum() < 0) throw new IllegalArgumentException("Price cannot be negative.");
        return price.divide(quantityInBase(quantity, unit), 2, RoundingMode.HALF_UP);
    }
    public static int compare(BigDecimal priceA, BigDecimal qtyA, String unitA, BigDecimal priceB, BigDecimal qtyB, String unitB) {
        if (!group(unitA).equals(group(unitB))) throw new IllegalArgumentException("Compare weight with weight, volume with volume or pieces with pieces.");
        if (priceA.signum() < 0 || priceB.signum() < 0) throw new IllegalArgumentException("Price cannot be negative.");
        // Compare exact cross products, not rounded display prices.
        return priceA.multiply(quantityInBase(qtyB, unitB)).compareTo(priceB.multiply(quantityInBase(qtyA, unitA)));
    }
    public static BigDecimal discount(BigDecimal mrp, BigDecimal price) {
        if (mrp.signum() <= 0 || price.signum() < 0) throw new IllegalArgumentException("MRP must be greater than zero.");
        return mrp.subtract(price).multiply(BigDecimal.valueOf(100)).divide(mrp, 2, RoundingMode.HALF_UP);
    }
    public static BigDecimal remaining(BigDecimal budget, BigDecimal total) {
        if (budget.signum() < 0 || total.signum() < 0) throw new IllegalArgumentException("Values cannot be negative.");
        return budget.subtract(total);
    }
    public static BigDecimal priceChange(BigDecimal oldPrice, BigDecimal newPrice) {
        return discount(oldPrice, newPrice).negate();
    }
    public static String format(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
