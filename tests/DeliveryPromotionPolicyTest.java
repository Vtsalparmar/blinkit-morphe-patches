import dev.vtsal.blinkit.extension.DeliveryPromotionPolicy;
import com.blinkit.commons.ui.ui.snippets.type2.CrystalSnippetDataType2;
import com.zomato.ui.atomiclib.data.text.TextData;
import java.util.List;
public final class DeliveryPromotionPolicyTest {
    static CrystalSnippetDataType2 row(String title,String subtitle){
        CrystalSnippetDataType2 r=new CrystalSnippetDataType2();
        TextData t=new TextData();t.text=title;r.title=t;
        TextData s=new TextData();s.text=subtitle;r.subtitle=s;return r;
    }
    public static void main(String[] args){
        Object voucher=row("Your Free Zomato Voucher is unlocked!","Flat ₹300 OFF on your first order on Zomato");
        Object status=row("Packing your order","Arriving in 12 minutes");
        Object partner=row("Your delivery partner","Add a tip");
        Object mixed=row("Your Free Zomato Voucher is unlocked!","Contact support");
        Object other=row("Zomato","Order details");
        List<?> original=List.of(status,voucher,partner,mixed,other);
        List<?> result=DeliveryPromotionPolicy.filter(original);
        if(!result.equals(List.of(status,partner,mixed,other))||original.size()!=5)throw new AssertionError("Unsafe tracking filter");
        List<?> safe=List.of(status,partner,mixed,other);
        if(DeliveryPromotionPolicy.filter(safe)!=safe)throw new AssertionError("Unexpected list replacement");
        System.out.println("Tracking promotion filter and essential order controls passed");
    }
}
