package ru.mirea.avia.android.util;
import org.junit.Test;
import java.math.BigDecimal;
import static org.junit.Assert.*;
public final class AnalyticsFormatterTest {
    @Test public void percentsAreBounded(){assertEquals(0,AnalyticsFormatter.percent(0,0));assertEquals(100,AnalyticsFormatter.percent(999,5));}
    @Test public void moneyHasCurrency(){assertTrue(AnalyticsFormatter.money(new BigDecimal("1500.50")).contains("₽"));}
    @Test public void formatsStatus(){assertEquals("Оплачено",AnalyticsFormatter.status("PAID"));}
}
