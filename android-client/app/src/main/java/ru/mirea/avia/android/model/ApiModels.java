package ru.mirea.avia.android.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** DTO зеркалируют JSON-контракты qihed/avia_pcs, ветка main от 11.12.2026. */
public final class ApiModels {
    private ApiModels() {}
    public enum Role { MODERATOR, ADMIN }
    public static final class LoginRequest {
        public final String login;
        public final String password;
        public final String clientType = "NATIVE";
        // В текущем серверном DTO поля clientType нет. User-Agent явно обозначает Android-клиент.
        public LoginRequest(String login, String password) { this.login = login; this.password = password; }
    }
    public static final class RefreshRequest {
        public final String refreshToken;
        public RefreshRequest(String token) { refreshToken = token; }
    }
    public static final class ChangePasswordRequest {
        public final String currentPassword;
        public final String newPassword;
        public ChangePasswordRequest(String current, String next) { currentPassword=current; newPassword=next; }
    }
    public static final class CurrentUser {
        public String id, login, displayName;
        public List<Role> roles;
        public boolean enabled, mustChangePassword;
        public boolean isAdmin() { return roles != null && roles.contains(Role.ADMIN); }
        public boolean canEdit() { return isAdmin() || (roles != null && roles.contains(Role.MODERATOR)); }
    }
    public static final class AuthResponse {
        public String tokenType, accessToken, refreshToken;
        public long expiresInSeconds;
        public boolean mustChangePassword;
        public CurrentUser user;
    }
    public static final class PageResponse<T> {
        public List<T> content;
        public int number, size, totalPages;
        public long totalElements;
        public boolean first, last;
    }
    public static final class Passenger {
        public String id, firstName, lastName, middleName;
        public String fullName() {
            String result = ((lastName == null ? "" : lastName) + " " + (firstName == null ? "" : firstName)).trim();
            return result.isEmpty() ? "Пассажир" : result;
        }
    }
    public static final class Flight {
        public String id, flightNumber, departureAirport, arrivalAirport, departureTime;
    }
    public static final class Booking {
        public String id, bookingCode, seatNumber, fareClass, status, urgencyLevel;
        public Passenger passenger;
        public Flight flight;
        public BigDecimal price;
        public boolean extraBaggage, archived;
        public long version;
        public List<String> tags;
    }
    public static final class NamedCount { public String name; public long count; }
    /** Существующий GET /api/analytics: показатели, уже доступные в backend. */
    public static final class Analytics {
        public long totalBookings, activeBookings, archivedBookings, totalPassengers, totalFlights;
        public BigDecimal revenue;
        public List<NamedCount> bookingsByStatus, bookingsByFareClass;
    }
    /** Дополнение GET /api/analytics/mobile; требует добавить MobileAnalyticsController в backend. */
    public static final class MobileAnalytics {
        public BigDecimal averagePrice;
        public long extraBaggageBookings;
        public List<NamedCount> bookingsByFlight, bookingsByUrgency;
    }
    public static final class ApiError {
        public String message, code, correlationId;
        public Map<String, String> validationErrors;
    }
}
