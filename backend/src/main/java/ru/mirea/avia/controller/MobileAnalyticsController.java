package ru.mirea.avia.controller;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.avia.domain.Booking;
import ru.mirea.avia.domain.UrgencyLevel;
import ru.mirea.avia.dto.AnalyticsResponse;
import ru.mirea.avia.repository.BookingRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Дополнение КР №4: средняя цена, логический признак (багаж),
 * группировка по рейсам-справочнику и по вычисляемой срочности.
 * Не затрагивает существующий GET /api/analytics.
 */
@RestController
@RequestMapping("/api/analytics/mobile")
public class MobileAnalyticsController {
    private final BookingRepository bookings;
    private final Clock clock;

    public MobileAnalyticsController(BookingRepository bookings, Clock clock) {
        this.bookings = bookings;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @GetMapping
    public MobileAnalyticsResponse mobile() {
        List<Booking> data = bookings.findAll();
        BigDecimal sum = data.stream().map(b -> b.price).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal average = data.isEmpty() ? BigDecimal.ZERO :
                sum.divide(BigDecimal.valueOf(data.size()), 2, RoundingMode.HALF_UP);
        long baggageCount = data.stream().filter(b -> b.extraBaggage).count();
        return new MobileAnalyticsResponse(
                average,
                baggageCount,
                grouped(data, b -> b.flight.flightNumber + " · " + b.flight.departureAirport + " → " + b.flight.arrivalAirport + " · " + b.flight.departureTime),
                grouped(data, b -> UrgencyLevel.calculate(b.status, b.archived, b.flight.departureTime, clock).name())
        );
    }

    private static List<AnalyticsResponse.GroupCount> grouped(List<Booking> data, Function<Booking, String> key) {
        Map<String, Long> counts = data.stream().collect(Collectors.groupingBy(key, Collectors.counting()));
        return counts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new AnalyticsResponse.GroupCount(e.getKey(), e.getValue()))
                .toList();
    }

    public record MobileAnalyticsResponse(
            BigDecimal averagePrice,
            long extraBaggageBookings,
            List<AnalyticsResponse.GroupCount> bookingsByFlight,
            List<AnalyticsResponse.GroupCount> bookingsByUrgency
    ) {}
}
