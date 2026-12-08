package dev.vtsal.blinkit.extension;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** Adapts only a temporary quantity label passed to a product-card UI converter. */
public final class ProductCardLabels {
    private static final String BASE_CARD = "com.blinkit.quickdelivery.compose.components.productcard.ProductCardBaseData";
    private static final String TEXT = "com.blinkit.commons.compose.data.elements.TextData";
    private static final String[] BASE_FIELDS = {"accessibilityText", "background", "clickInteraction", "identity", "tracking"};
    private ProductCardLabels() {}

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
    private static String text(Object data) throws ReflectiveOperationException {
        if (data == null || !TEXT.equals(data.getClass().getName())) return null;
        return (String) field(data.getClass(), "text").get(data);
    }
    public static Object annotate(Object card, Object label) {
        if (card == null || label == null) return label;
        try {
            Class<?> cls = label.getClass();
            if (!TEXT.equals(cls.getName())) return label;
            if (Boolean.TRUE.equals(field(cls, "markdown").get(label))) return label;
            Class<?> model = card.getClass();
            while (model != null && !BASE_CARD.equals(model.getName())) model = model.getSuperclass();
            if (model == null) return label;
            Object pricing = field(model, "priceContainer").get(card);
            if (pricing == null) return label;
            Object tag = field(pricing.getClass(), "price").get(pricing);
            if (tag == null) return label;
            String selling = text(field(tag.getClass(), "title").get(tag));
            String mrp = text(field(pricing.getClass(), "mrp").get(pricing));
            String original = text(label);
            String updated = AutomaticPriceLabel.annotate(original, selling, mrp);
            if (updated == null || updated.equals(original)) return label;
            // The APK's static TextData.G(TextData,String) creates a copy, leaving the input model untouched.
            Method copy = cls.getDeclaredMethod("G", cls, String.class);
            Object result = copy.invoke(null, label, updated);
            if (result == null || result == label || result.getClass() != cls) return label;
            // G copies TextData style fields but not its BaseData metadata; preserve those on the UI copy.
            Class<?> base = cls.getSuperclass();
            for (String name : BASE_FIELDS) {
                Field f = field(base, name);
                f.set(result, f.get(label));
            }
            return result;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // Fail open: if the input model differs, keep the unmodified quantity label.
            return label;
        }
    }
}
