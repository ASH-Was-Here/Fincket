import com.fincket.app.util.*;
import java.math.*;
import java.util.*;

public class AuditTest {
  static int n;

  static void ok(boolean b) {
    if (!b) throw new AssertionError(n);
    n++;
  }

  static void bad(Runnable r) {
    try {
      r.run();
      throw new AssertionError();
    } catch (IllegalArgumentException e) {
      n++;
    }
  }

  public static void main(String[] a) {
    ok(AmountParser.parse("۱۲٬۳۴۵٫۵") == 12345.5);
    bad(() -> AmountParser.parse("1,23"));
    ok(DateKey.normalize("۲۰۲۴-۰۲-۲۹").equals("2024-02-29"));
    bad(() -> DateKey.normalize("2023-02-29"));
    ok(FinanceMath.sum(Arrays.asList(.1, .2)) == .3);
    ok(GoalMath.ceil(101, 10) == 11);
    ok(!GoalMath.valid(100, -101));
    ok(BudgetForecast.progress(120, 100) == 100);
    ok(BudgetForecast.projected(100, 10, 30) == 300);
    var p = InstallmentPlanner.build(300, 100, 3, 0, "2024-01-31");
    ok(p.rows.size() == 3);
    ok(p.rows.get(1).date.equals("2024-02-29"));
    ok(p.rows.get(2).closingBalance == 0);
    bad(() -> InstallmentPlanner.build(300, 100, 3, 0, "2024-02-31"));
    ok(InstallmentPlanner.build(10000, 1, 3, 12, "2024-01-01").insufficientPayment);
    var items =
        Arrays.asList(
            new Settlement.Item("small", 100, 0, BigDecimal.ZERO),
            new Settlement.Item("high", 200, 0, BigDecimal.TEN));
    ok(Settlement.run(items, 100, false, false).order.get(0).equals("small"));
    ok(Settlement.run(items, 200, true, false).order.get(0).equals("high"));
    ok(Settlement.run(items, 100, false, false).complete);
    System.out.println(n + " passed");
  }
}
