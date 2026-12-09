package dev.vtsal.blinkit.extension;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

/** Read-only, version-specific cart subtotal. No network, persistence or checkout mutation. */
public final class LiveCartValue {
    private static final String CART = "com.blinkit.quickdelivery.base.cart.f";
    private static final String ITEM = "com.blinkit.commons.core.cart.models.CartItemData";
    private static final String COMPOSE_TEXT = "com.blinkit.blink.elements.compose.elements.text.models.e";
    private static final WeakHashMap<View, Boolean> TITLES = new WeakHashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable REFRESH = LiveCartValue::refresh;
    private static final View.OnAttachStateChangeListener ATTACH = new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View v) { update(v, subtotal()); }
        @Override public void onViewDetachedFromWindow(View v) {}
    };
    private LiveCartValue() {}

    private static boolean enabled() { return RuntimePreferences.enabled("cart_value"); }
    private static boolean validPrice(Object value) {
        if (!(value instanceof Number)) return false;
        double d = ((Number)value).doubleValue();
        return !Double.isNaN(d) && !Double.isInfinite(d) && d >= 0;
    }
    private static final class Reader {
        final Class<?> item;
        final Method active, items, ui, amount, paid, quantity, unavailable, fullPriceCount, price, mrp, rawQuantity;
        Reader() throws ReflectiveOperationException {
            active = Class.forName(CART).getMethod("q");
            items = active.getReturnType().getMethod("b");
            item = Class.forName(ITEM);
            ui = item.getMethod("d"); amount = item.getMethod("r");
            paid = item.getMethod("f"); quantity = item.getMethod("g"); unavailable = item.getMethod("s");
            Class<?> uiType = ui.getReturnType();
            fullPriceCount = uiType.getMethod("F"); price = uiType.getMethod("U"); mrp = uiType.getMethod("T");
            rawQuantity = uiType.getMethod("Y");
        }
        BigDecimal read() throws ReflectiveOperationException {
            Object cart = active.invoke(null);
            if (cart == null) return null;
            Object data = items.invoke(cart);
            if (!(data instanceof List)) return null;
            BigDecimal total = BigDecimal.ZERO;
            boolean nonempty = false;
            for (Object line : new ArrayList<>((List<?>)data)) {
                if (!item.isInstance(line)) return null;
                Object row = ui.invoke(line);
                if (row == null || rawQuantity.invoke(row) == null) return null;
                int n = (Integer)quantity.invoke(line), regular = (Integer)paid.invoke(line),
                    full = (Integer)fullPriceCount.invoke(row), missing = (Integer)unavailable.invoke(line);
                if (n < 0 || regular < 0 || full < 0 || missing != 0 || (long)regular + full > n) return null;
                if (n == 0) continue;
                if ((regular > 0 && !validPrice(price.invoke(row))) || (full > 0 && !validPrice(mrp.invoke(row)))) return null;
                Object value = amount.invoke(line);
                if (!(value instanceof Number)) return null;
                total = CartValuePolicy.line(total, ((Number)value).doubleValue());
                if (total == null) return null;
                nonempty = true;
            }
            return nonempty ? total : null;
        }
    }
    private static volatile Reader reader;
    private static BigDecimal subtotal() {
        if (!enabled()) return null;
        try {
            Reader r = reader;
            if (r == null) { r = new Reader(); reader = r; }
            return r.read();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }
    public static void bind(View title) {
        if (title == null) return;
        try {
            if (Looper.myLooper() != Looper.getMainLooper()) {
                title.post(() -> bind(title)); return;
            }
            if (!TITLES.containsKey(title)) {
                TITLES.put(title, Boolean.TRUE);
                title.addOnAttachStateChangeListener(ATTACH);
            }
            update(title, subtotal());
        } catch (RuntimeException | LinkageError ignored) {}
    }
    private static void update(View view, BigDecimal amount) {
        try {
            Object value = view.getClass().getMethod("getText").invoke(view);
            if (!(value instanceof CharSequence)) return;
            String original = value.toString();
            String next = CartValuePolicy.title(original, amount);
            if (!original.equals(next))
                view.getClass().getMethod("setText", CharSequence.class).invoke(view, next);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
    }
    private static void refresh() {
        BigDecimal amount = subtotal();
        for (View title : new ArrayList<>(TITLES.keySet())) {
            if (title != null && title.isAttachedToWindow()) update(title, amount);
        }
    }
    public static void changed() {
        // Native modifier returns before its store publishes; coalesce rapid changes and re-read the live store.
        try {
            MAIN.removeCallbacks(REFRESH);
            MAIN.postDelayed(REFRESH, 60);
            MAIN.postDelayed(REFRESH, 250);
        } catch (RuntimeException | LinkageError ignored) {}
    }
    public static Object composeTitle(Object stock) {
        if (stock == null || !COMPOSE_TEXT.equals(stock.getClass().getName())) return stock;
        try {
            Class<?> type = stock.getClass();
            Field field = type.getDeclaredField("a"); field.setAccessible(true);
            Object value = field.get(stock);
            if (!(value instanceof String)) return stock;
            String original = (String)value;
            String next = CartValuePolicy.title(original, subtotal());
            if (original.equals(next)) return stock;
            // Native copy helper, mask preserves every field except the title string.
            for (Method m : type.getDeclaredMethods()) {
                Class<?>[] p = m.getParameterTypes();
                if ("a".equals(m.getName()) && java.lang.reflect.Modifier.isStatic(m.getModifiers())
                        && p.length == 12 && p[0] == type && p[1] == String.class && p[11] == int.class
                        && m.getReturnType() == type) {
                    return m.invoke(null, stock, next, null, null, 0, null, null, null, null, null, null, 0x3fffe);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {}
        return stock;
    }
}
