package ru.mirea.avia.android.util;
import org.junit.Test;
import static org.junit.Assert.*;
public final class BookingFormatterTest {
    @Test public void flightRoute(){assertEquals("SU123 · SVO → LED",BookingFormatter.flight("SU123","SVO","LED"));}
}
