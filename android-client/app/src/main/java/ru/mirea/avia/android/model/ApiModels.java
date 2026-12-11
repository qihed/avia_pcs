package ru.mirea.avia.android.model;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** DTO зеркалируют JSON-контракты backend Авиа ПЦС. */
public final class ApiModels {
    private ApiModels() {}

    public enum Role { MODERATOR, ADMIN }

    public static final class LoginRequest {
        public final String login;
        public final String password;
        public final String clientType = "NATIVE";

        public LoginRequest(String login, String password) {
            this.login = login;
            this.password = password;
        }
    }

    public static final class RefreshRequest {
        public final String refreshToken;
        public RefreshRequest(String token) { refreshToken = token; }
    }

    public static final class ChangePasswordRequest {
        public final String currentPassword;
        public final String newPassword;
        public ChangePasswordRequest(String current, String next) {
            currentPassword = current;
            newPassword = next;
        }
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
        public String id, lastName, firstName, middleName, birthDate, documentType, documentNumber, email, phone, createdAt;

        public String fullName() {
            StringBuilder sb = new StringBuilder();
            if (lastName != null && !lastName.isBlank()) sb.append(lastName.trim());
            if (firstName != null && !firstName.isBlank()) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(firstName.trim());
            }
            if (middleName != null && !middleName.isBlank()) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(middleName.trim());
            }
            return sb.length() == 0 ? "Пассажир" : sb.toString();
        }
    }

    public static final class PassengerRequest {
        public final String lastName, firstName, middleName, birthDate, documentType, documentNumber, email, phone;

        public PassengerRequest(String lastName, String firstName, String middleName, String birthDate,
                                String documentType, String documentNumber, String email, String phone) {
            this.lastName = lastName;
            this.firstName = firstName;
            this.middleName = middleName;
            this.birthDate = birthDate;
            this.documentType = documentType;
            this.documentNumber = documentNumber;
            this.email = email;
            this.phone = phone;
        }
    }

    public static final class Flight {
        public String id, flightNumber, airline, departureAirport, arrivalAirport, departureTime, arrivalTime, aircraftType, status, updatedAt;
        public int totalSeats;
        public BigDecimal basePrice;
        public boolean active;
        public long version;
    }

    public static final class FlightRequest {
        public final String flightNumber, airline, departureAirport, arrivalAirport, departureTime, arrivalTime, aircraftType, status;
        public final int totalSeats;
        public final BigDecimal basePrice;
        public final boolean active;
        public final Long version;

        public FlightRequest(String flightNumber, String airline, String departureAirport, String arrivalAirport,
                             String departureTime, String arrivalTime, String aircraftType, int totalSeats,
                             BigDecimal basePrice, String status, boolean active, Long version) {
            this.flightNumber = flightNumber;
            this.airline = airline;
            this.departureAirport = departureAirport;
            this.arrivalAirport = arrivalAirport;
            this.departureTime = departureTime;
            this.arrivalTime = arrivalTime;
            this.aircraftType = aircraftType;
            this.totalSeats = totalSeats;
            this.basePrice = basePrice;
            this.status = status;
            this.active = active;
            this.version = version;
        }
    }

    public static final class Booking {
        public String id, bookingCode, seatNumber, fareClass, status, urgencyLevel, createdAt, updatedAt;
        public Passenger passenger;
        public Flight flight;
        public BigDecimal price;
        public boolean extraBaggage, archived;
        public long version;
        public List<String> tags;
    }

    public static final class BookingRequest {
        public final String passengerId, flightId, seatNumber, fareClass;
        public final BigDecimal price;
        public final boolean extraBaggage;
        public final Long version;

        public BookingRequest(String passengerId, String flightId, String seatNumber, String fareClass,
                              BigDecimal price, boolean extraBaggage, Long version) {
            this.passengerId = passengerId;
            this.flightId = flightId;
            this.seatNumber = seatNumber;
            this.fareClass = fareClass;
            this.price = price;
            this.extraBaggage = extraBaggage;
            this.version = version;
        }
    }

    public static final class StatusRequest {
        public final String status;
        public final long version;
        public StatusRequest(String status, long version) {
            this.status = status;
            this.version = version;
        }
    }

    public static final class VersionRequest {
        public final long version;
        public VersionRequest(long version) { this.version = version; }
    }

    public static final class TagsRequest {
        public final List<String> tags;
        public final long version;
        public TagsRequest(List<String> tags, long version) {
            this.tags = tags;
            this.version = version;
        }
    }

    public static final class TagUsage {
        public String tag;
        public long count;
    }

    public static final class BulkRequest {
        public final List<String> ids;
        public final String action;
        public final String status;
        public final String tag;

        public BulkRequest(List<String> ids, String action, String status, String tag) {
            this.ids = ids;
            this.action = action;
            this.status = status;
            this.tag = tag;
        }
    }

    public static final class BulkFailure {
        public String id, bookingCode, message;
    }

    public static final class BulkResult {
        public int requested, succeeded;
        public List<BulkFailure> failures;
    }

    public static final class BookingNote {
        public String id, bookingId, authorId, authorName, text, createdAt, updatedAt;
        public boolean pinned;
    }

    public static final class NoteRequest {
        public final String text;
        public final boolean pinned;
        public NoteRequest(String text, boolean pinned) {
            this.text = text;
            this.pinned = pinned;
        }
    }

    public static final class CsvExportResponse {
        public String filename, csv;
    }

    public static final class CsvPreviewRow {
        public int line;
        public String bookingCode, status, error;
        public Boolean archived;
        public boolean valid;
    }

    public static final class CsvPreviewResponse {
        public int totalRows, validRows, invalidRows;
        public List<CsvPreviewRow> rows;
    }

    public static final class AdminUser {
        public String id, login, displayName, lockedUntil, lastLoginAt, createdAt, updatedAt;
        public List<Role> roles;
        public boolean enabled, mustChangePassword, locked;
        public int failedAttempts;
        public long version;
    }

    public static final class CreateUserRequest {
        public final String login, displayName;
        public final List<Role> roles;
        public CreateUserRequest(String login, String displayName, List<Role> roles) {
            this.login = login;
            this.displayName = displayName;
            this.roles = roles;
        }
    }

    public static final class UpdateUserRequest {
        public final String displayName;
        public final List<Role> roles;
        public final boolean enabled;
        public final long version;
        public UpdateUserRequest(String displayName, List<Role> roles, boolean enabled, long version) {
            this.displayName = displayName;
            this.roles = roles;
            this.enabled = enabled;
            this.version = version;
        }
    }

    public static final class UserWithPasswordResponse {
        public AdminUser user;
        public String temporaryPassword;
    }

    public static final class AuditEvent {
        public String id, userId, username, eventType, entityType, entityId, description, correlationId, createdAt;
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
