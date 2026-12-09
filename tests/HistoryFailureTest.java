import dev.vtsal.blinkit.extension.HistoryFailure;
import java.lang.reflect.InvocationTargetException;
public final class HistoryFailureTest{
    static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        IllegalStateException cause=new IllegalStateException("https://example.com/?token=secret-123");
        cause.setStackTrace(new StackTraceElement[]{
            new StackTraceElement("com.blinkit.commonwidgetized.core.repository.o","y","private-account-file",123),
            new StackTraceElement("other.package.Private","secret","private",1)
        });
        String s=HistoryFailure.describe(new InvocationTargetException(cause,"private user data"));
        ok(s.contains("InvocationTargetException")&&s.contains("IllegalStateException"));
        ok(s.contains("com.blinkit.commonwidgetized.core.repository.o.y"));
        ok(!s.contains("secret-123")&&!s.contains("example.com")&&!s.contains("private")&&!s.contains("other.package"));
        ok("Unknown".equals(HistoryFailure.describe(null)));
        System.out.println("History failure privacy and exception-chain tests passed");
    }
}
