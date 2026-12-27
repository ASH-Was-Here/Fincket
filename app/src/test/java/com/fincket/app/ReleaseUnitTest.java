package com.fincket.app;

import static org.junit.Assert.*;

import com.fincket.app.util.*;
import java.math.BigDecimal;
import org.junit.Test;

public class ReleaseUnitTest {
  @Test
  public void capturesAdjacentCell() {
    String table =
        "<table><tr><td class='text-right'>نرخ فعلی</td><td"
            + " class='text-left'>۲٬۸۶۵٬۰۰۰</td></tr></table>";
    assertEquals(new BigDecimal("2865000"), ExchangeRate.parse(table));
    for (String number : new String[] {"0", "-12", "2,1", "2.5", "N/A", "۱۲۳/۴۵"})
      assertThrows(
          IllegalArgumentException.class,
          () -> ExchangeRate.parse(table.replace("۲٬۸۶۵٬۰۰۰", number)));
    assertThrows(
        IllegalArgumentException.class,
        () -> ExchangeRate.parse(table.replace("نرخ فعلی", "روز قبل")));
  }

  @Test
  public void exactMoney() {
    assertEquals(101, FinanceMath.minor(new BigDecimal("1.005")));
    assertEquals(80, FinanceMath.threshold(new BigDecimal("0.24"), new BigDecimal("0.30")));
  }

  @Test
  public void search() {
    assertEquals("خرید 123.45", LedgerExport.normalize(" خريد ۱۲۳٫۴۵ "));
  }
}
