import com.fincket.app.util.Settlement;
import java.math.*;
import java.util.*;

public class SettlementPlanTest {
  public static void main(String[] args) {
    List<Settlement.Item> x =
        Arrays.asList(
            new Settlement.Item("small", 1000, 100, BigDecimal.ZERO),
            new Settlement.Item("high", 3000, 100, BigDecimal.TEN));
    Settlement.Result s = Settlement.run(x, 500, false, false),
        a = Settlement.run(x, 500, true, false);
    if (s.firstPriority != 0
        || a.firstPriority != 1
        || !s.firstPayments.equals(Arrays.asList(BigDecimal.valueOf(400), BigDecimal.valueOf(100)))
        || !a.firstPayments.equals(Arrays.asList(BigDecimal.valueOf(100), BigDecimal.valueOf(400)))
        || !s.complete
        || !a.complete
        || !Settlement.run(x, 100, false, false).firstPayments.isEmpty()
        || x.get(0).balance != 1000) throw new AssertionError();
    System.out.println("8 checks passed");
  }
}
