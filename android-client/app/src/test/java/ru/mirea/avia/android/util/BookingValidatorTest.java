package ru.mirea.avia.android.util;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public final class BookingValidatorTest {
    @Test
    public void validatesSeatNumber() {
        assertNull(BookingValidator.validateSeat("12A"));
        assertNull(BookingValidator.validateSeat("1f"));
        assertNotNull(BookingValidator.validateSeat("0A"));
        assertNotNull(BookingValidator.validateSeat("12G"));
        assertNotNull(BookingValidator.validateSeat(""));
    }

    @Test
    public void validatesPrice() {
        assertNull(BookingValidator.validatePrice("14500.50"));
        assertNull(BookingValidator.validatePrice("100,25"));
        assertNotNull(BookingValidator.validatePrice("0"));
        assertNotNull(BookingValidator.validatePrice("-50"));
        assertNotNull(BookingValidator.validatePrice("12.345"));
    }

    @Test
    public void parsesAndJoinsTags() {
        List<String> tags = BookingValidator.parseTags("VIP, window; vip  urgent");
        assertEquals(List.of("vip", "window", "urgent"), tags);
        assertEquals("vip, window, urgent", BookingValidator.joinTags(tags));
    }

    @Test
    public void computesAllowedNextStatuses() {
        assertArrayEquals(new String[]{"PAID", "CANCELLED"}, BookingValidator.allowedNextStatuses("CREATED"));
        assertArrayEquals(new String[]{"CHECKED_IN", "CANCELLED"}, BookingValidator.allowedNextStatuses("PAID"));
        assertArrayEquals(new String[]{"COMPLETED"}, BookingValidator.allowedNextStatuses("CHECKED_IN"));
        assertArrayEquals(new String[]{}, BookingValidator.allowedNextStatuses("COMPLETED"));
    }

    @Test
    public void validatesFlightAndFormatsStatus() {
        assertNull(BookingValidator.validateFlight(
                "SU100", "Аэрофлот", "SVO", "LED",
                "2026-12-20T10:30", "2026-12-20T12:00",
                "Airbus A320", "180", "9500.00"));
        assertNotNull(BookingValidator.validateFlight(
                "SU100", "Аэрофлот", "SVO", "SVO",
                "2026-12-20T10:30", "2026-12-20T12:00",
                "Airbus A320", "180", "9500.00"));
        assertEquals("По расписанию", BookingValidator.flightStatus("SCHEDULED"));
        assertEquals("Паспорт РФ", BookingValidator.documentType("PASSPORT_RF"));
    }
}
