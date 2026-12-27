package com.fincket.app;

import static org.junit.Assert.*;

import com.fincket.app.data.entity.Budget;
import com.fincket.app.util.BudgetPeriod;
import com.fincket.app.util.BudgetPolicy;
import java.util.Arrays;
import java.util.Collections;
import java.util.GregorianCalendar;
import java.util.HashSet;
import org.junit.Test;

public class BudgetPolicyTest {
  private static Budget row(int id, int year, int month) {
    Budget b = new Budget(1000, month, year);
    b.setId(id);
    return b;
  }

  private static long noon(int month, int day) {
    return new GregorianCalendar(2026, month - 1, day, 12, 0).getTimeInMillis();
  }

  @Test
  public void boundaries() {
    BudgetPeriod fa = BudgetPeriod.of(1405, 1);
    assertEquals("2026-03-21", fa.start);
    assertEquals("2026-04-21", fa.end);
    assertFalse(fa.contains("2026-03-20"));
    assertTrue(fa.contains("2026-03-21"));
    assertTrue(fa.contains("2026-04-20"));
    assertFalse(fa.contains("2026-04-21"));
    assertFalse(fa.overlaps(BudgetPeriod.of(1405, 2)));
    assertFalse(BudgetPeriod.of(2026, 12).overlaps(BudgetPeriod.of(2027, 1)));
    assertEquals(29, BudgetPeriod.of(2024, 2).days);
    assertEquals(28, BudgetPeriod.of(2025, 2).days);
    assertEquals(31, fa.days);
    assertEquals(30, BudgetPeriod.of(1405, 7).days);
  }

  @Test
  public void symmetricOverlapAndOwnRow() {
    Budget fa = row(1, 1405, 1);
    Budget march = row(2, 2026, 3);
    Budget april = row(3, 2026, 4);
    Budget may = row(4, 2026, 5);
    assertSame(fa, BudgetPolicy.collision(march, Collections.singletonList(fa)));
    assertSame(fa, BudgetPolicy.collision(april, Collections.singletonList(fa)));
    assertSame(march, BudgetPolicy.collision(fa, Collections.singletonList(march)));
    assertSame(april, BudgetPolicy.collision(fa, Collections.singletonList(april)));
    assertNull(BudgetPolicy.collision(fa, Arrays.asList(fa, may)));
    assertSame(fa, BudgetPolicy.collision(row(0, 1405, 1), Collections.singletonList(fa)));
    assertEquals(
        new HashSet<>(Arrays.asList(1, 2, 3)),
        BudgetPolicy.conflicts(Arrays.asList(may, april, march, fa)));
    assertSame(march, BudgetPolicy.collision(row(4, 1405, 1), Arrays.asList(march, may)));
    assertEquals(5, may.getMonth());
  }

  @Test
  public void legacyConflictNeverPicksFirstOrLatest() {
    Budget fa = row(101, 1405, 1);
    Budget april = row(1, 2026, 4);
    assertTrue(BudgetPolicy.at(Arrays.asList(fa, april), noon(4, 1)).conflict);
    assertTrue(BudgetPolicy.at(Arrays.asList(april, fa), noon(4, 20)).conflict);
    assertNull(BudgetPolicy.at(Arrays.asList(fa, april), noon(4, 1)).budget);
    assertSame(fa, BudgetPolicy.at(Arrays.asList(fa, april), noon(3, 31)).budget);
    assertSame(april, BudgetPolicy.at(Arrays.asList(fa, april), noon(4, 21)).budget);
    assertSame(fa, BudgetPolicy.at(Collections.singletonList(fa), noon(4, 1)).budget);
    assertEquals(12, BudgetPolicy.at(Collections.singletonList(fa), noon(4, 1)).period.day);
    assertNull(BudgetPolicy.at(Arrays.asList(fa, april), noon(5, 1)).budget);
    assertFalse(BudgetPolicy.at(Collections.emptyList(), noon(4, 1)).conflict);
  }
}
