package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.math.BigDecimal;

/** Offline tools with manually entered prices. Does not read Blinkit's account or cart. */
public final class SmartShoppingActivity extends Activity {
    private LinearLayout page;
    private int nextId = 10000;
    private static final String[] UNITS = {"g", "kg", "ml", "L", "piece"};

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(28), dp(20), dp(32));
        scroll.addView(page, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        heading("Smart shopping tools");
        text("Offline calculator • Enter prices yourself. Blinkit prices and orders are never changed.", 15);
        heading("1. Compare pack sizes");
        EditText priceA = input("Pack A price (₹)");
        EditText qtyA = input("Pack A quantity");
        Spinner unitA = units();
        EditText priceB = input("Pack B price (₹)");
        EditText qtyB = input("Pack B quantity");
        Spinner unitB = units();
        TextView compareResult = result();
        button("Compare value", () -> {
            BigDecimal a = val(priceA), b = val(priceB), qa = val(qtyA), qb = val(qtyB);
            String ua = unit(unitA), ub = unit(unitB);
            BigDecimal perA = ShoppingCalculator.unitPrice(a, qa, ua);
            BigDecimal perB = ShoppingCalculator.unitPrice(b, qb, ub);
            int order = ShoppingCalculator.compare(a, qa, ua, b, qb, ub);
            return "Pack A: ₹" + money(perA) + "/" + ShoppingCalculator.group(ua)
                + "\nPack B: ₹" + money(perB) + "/" + ShoppingCalculator.group(ub)
                + "\n" + (order < 0 ? "Pack A is better value." : order > 0 ? "Pack B is better value." : "Equal value.");
        }, compareResult);
        button("Calculate Pack A unit price only", () -> {
            String u = unit(unitA);
            return "₹" + money(ShoppingCalculator.unitPrice(val(priceA), val(qtyA), u)) + "/" + ShoppingCalculator.group(u);
        }, compareResult);

        heading("2. Real discount");
        EditText mrp = input("Printed MRP (₹)");
        EditText offer = input("Current selling price (₹)");
        TextView discountResult = result();
        button("Calculate discount", () -> {
            BigDecimal m = val(mrp), p = val(offer), d = ShoppingCalculator.discount(m, p);
            return d.signum() >= 0 ? "Discount: " + money(d) + "%\nYou save ₹" + money(m.subtract(p))
                : "Selling price is " + money(d.abs()) + "% above entered MRP.";
        }, discountResult);

        heading("3. Budget check");
        EditText budget = input("Your budget (₹)");
        EditText total = input("Cart total including fees (₹)");
        TextView budgetResult = result();
        button("Check budget", () -> {
            BigDecimal r = ShoppingCalculator.remaining(val(budget), val(total));
            return r.signum() >= 0 ? "Remaining: ₹" + money(r) : "Over budget by ₹" + money(r.abs());
        }, budgetResult);

        heading("4. Price change");
        EditText before = input("Previous observed price (₹)");
        EditText now = input("Current observed price (₹)");
        TextView changeResult = result();
        button("Check price change", () -> {
            BigDecimal old = val(before), current = val(now), change = ShoppingCalculator.priceChange(old, current);
            if (change.signum() == 0) return "Price unchanged.";
            return (change.signum() < 0 ? "Price dropped " : "Price increased ") + money(change.abs())
                + "% (₹" + money(current.subtract(old).abs()) + ")";
        }, changeResult);
        text("Compare equivalent quantities. Actual payable amounts depend on Blinkit's checkout.", 14);
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private TextView text(String label, int size) {
        TextView view = new TextView(this);
        view.setText(label); view.setTextSize(size); view.setPadding(0, dp(5), 0, dp(5));
        page.addView(view); return view;
    }
    private void heading(String label) {
        TextView v = text(label, 21); v.setTypeface(null, Typeface.BOLD);
        v.setPadding(0, dp(20), 0, dp(8));
    }
    private EditText input(String label) {
        text(label, 14);
        EditText field = new EditText(this);
        field.setId(nextId++);
        field.setSingleLine(true);
        field.setHint("0");
        field.setContentDescription(label);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        page.addView(field); return field;
    }
    private Spinner units() {
        Spinner s = new Spinner(this);
        s.setId(nextId++);
        s.setContentDescription("Pack quantity unit");
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, UNITS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(adapter); page.addView(s); return s;
    }
    private TextView result() {
        TextView v = text("Enter values to calculate.", 17);
        v.setTypeface(null, Typeface.BOLD);
        v.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        return v;
    }
    private interface Calculation { String run(); }
    private void button(String label, Calculation calculation, TextView output) {
        Button b = new Button(this); b.setText(label);
        b.setOnClickListener(v -> {
            try { output.setText(calculation.run()); }
            catch (IllegalArgumentException | ArithmeticException e) { output.setText(e.getMessage() == null ? "Invalid input." : e.getMessage()); }
        });
        page.addView(b);
    }
    private static BigDecimal val(EditText e) { return ShoppingCalculator.number(e.getText().toString()); }
    private static String unit(Spinner s) { return (String) s.getSelectedItem(); }
    private static String money(BigDecimal n) { return ShoppingCalculator.format(n); }
}
