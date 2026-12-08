import dev.vtsal.blinkit.core.ShoppingMath as S
import java.math.BigDecimal as B
fun main() {
    fun eq(a: B?, b: String) { check(a?.compareTo(B(b)) == 0) { "$a != $b" } }
    eq(S.unitPrice(B("30"), B("500"), "ml")?.amount, "60")
    eq(S.unitPrice(B("56"), B("1"), "L")?.amount, "56")
    eq(S.unitPrice(B("80"), B("250"), "g")?.amount, "320")
    check(S.unitPrice(B("10"), B.ZERO, "g") == null)
    check(S.unitPrice(B("10"), B.ONE, "packet") == null)
    check(S.unitPrice(B("-1"), B.ONE, "kg") == null)
    eq(S.discount(B("200"), B("150")), "25")
    eq(S.discount(B("100"), B("120")), "-20")
    check(S.discount(B.ZERO, B.ONE) == null)
    eq(S.priceChange(B("100"), B("80")), "-20")
    check(S.exceedsBudget(B("101"), B("100")))
    check(!S.exceedsBudget(B("100"), B("100")))
    val p = listOf(S.Product("a", B("30"), B("500"), "ml"), S.Product("b", B("56"), B.ONE, "L"), S.Product("c", B.ONE, B.ONE, "kg"))
    check(S.bestValue(p, "L").map { it.id } == listOf("b", "a"))
    println("13 checks passed")
}
