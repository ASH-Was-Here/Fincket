import com.fincket.app.util.ReminderPeriod;

class ReminderPeriodTest {
  public static void main(String[] x) {
    String[][] cases = {
      {"2024-01-31", "2024-02-29", "3", "2024-02-29"},
      {"2024-01-31", "2024-03-30", "3", "2024-02-29"},
      {"2024-01-31", "2024-03-31", "3", "2024-03-31"},
      {"2024-01-01", "2024-01-09", "2", "2024-01-08"},
      {"2024-01-01", "2024-01-09", "1", "2024-01-09"}
    };
    for (String[] c : cases)
      if (!c[3].equals(ReminderPeriod.occurrence(c[0], c[1], Integer.parseInt(c[2]))))
        throw new AssertionError();
    if (ReminderPeriod.occurrence("2024-01-02", "2024-01-01", 1) != null
        || ReminderPeriod.occurrence("2024-01-01", "2024-01-02", 0) != null)
      throw new AssertionError();
    System.out.println("7 passed");
  }
}
