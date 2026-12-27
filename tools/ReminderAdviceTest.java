import com.fincket.app.util.*;
import java.math.*;
import java.util.*;

public class ReminderAdviceTest {
  static void check(boolean b) {
    if (!b) throw new AssertionError();
  }

  public static void main(String[] args) {
    List<Settlement.Item> a =
        Arrays.asList(
            new Settlement.Item("small", 1000, 100, BigDecimal.ZERO),
            new Settlement.Item("high", 3000, 100, BigDecimal.TEN));
    check(ReminderAdvice.plan(a, 500, 1, false).firstPriority == 0);
    check(ReminderAdvice.plan(a, 500, 2, false).firstPriority == 1);
    check(ReminderAdvice.plan(a, 100, 1, false).shortfall);
    check(ReminderAdvice.plan(a, 500, 0, false) == null);
    check(ReminderAdvice.plan(a, 500, 1, false).firstPayments.get(0).longValueExact() == 400);
    check(ReminderAdvice.saving(1000, "2026-12-01", "2026-12-11", 1) == 100);
    check(ReminderAdvice.saving(1000, "2026-12-01", "2026-12-11", 2) == 700);
    check(ReminderAdvice.saving(1000, "2026-12-01", "2026-12-11", 3) == 1000);
    check(ReminderAdvice.saving(1000, "2026-12-01", "", 1) == 0);
    check(ReminderAdvice.saving(1000, "2026-12-11", "2026-12-01", 1) == 0);
    System.out.println("10 assertions passed");
  }
}
