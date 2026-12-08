package dev.vtsal.blinkit.core
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

object ShoppingMath {
    data class UnitPrice(val amount: BigDecimal, val unit: String)
    data class Product(val id: String, val price: BigDecimal, val quantity: BigDecimal, val unit: String)
    private fun ratio(n: BigDecimal, d: BigDecimal) = n.divide(d, 2, RoundingMode.HALF_UP)
    fun unitPrice(price: BigDecimal, quantity: BigDecimal, unit: String): UnitPrice? {
        if (price.signum() < 0 || quantity.signum() <= 0) return null
        val (scale, label) = when (unit.trim().lowercase(Locale.ROOT)) {
            "g", "gm", "gram", "grams" -> BigDecimal(1000) to "kg"
            "kg" -> BigDecimal.ONE to "kg"
            "ml" -> BigDecimal(1000) to "L"
            "l", "litre", "liter" -> BigDecimal.ONE to "L"
            "pc", "pcs", "piece", "pieces" -> BigDecimal.ONE to "piece"
            else -> return null
        }
        return UnitPrice(ratio(price.multiply(scale), quantity), label)
    }
    fun discount(mrp: BigDecimal, price: BigDecimal): BigDecimal? =
        if (mrp.signum() <= 0 || price.signum() < 0) null else ratio(mrp.subtract(price).multiply(BigDecimal(100)), mrp)
    fun priceChange(old: BigDecimal, current: BigDecimal): BigDecimal? =
        if (old.signum() <= 0 || current.signum() < 0) null else ratio(current.subtract(old).multiply(BigDecimal(100)), old)
    fun exceedsBudget(total: BigDecimal, budget: BigDecimal): Boolean {
        require(total.signum() >= 0 && budget.signum() >= 0)
        return total > budget
    }
    fun bestValue(products: List<Product>, unit: String): List<Product> = products.mapNotNull { p ->
        unitPrice(p.price, p.quantity, p.unit)?.takeIf { it.unit == unit }?.let { p to it.amount }
    }.sortedBy { it.second }.map { it.first }
}
