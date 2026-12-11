package ru.mirea.avia.android.util;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Клиентская валидация и форматирование предметной области авиабронирований. */
public final class BookingValidator {
    private static final Pattern SEAT_PATTERN = Pattern.compile("^[1-9][0-9]?[A-F]$");
    private static final Pattern FLIGHT_NUMBER_PATTERN = Pattern.compile("^[A-Z0-9]{2,8}$");
    private static final Pattern IATA_PATTERN = Pattern.compile("^[A-Z]{3}$");
    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern DATETIME_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2})?$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[+0-9 ()-]{5,20}$");
    private static final Pattern LOGIN_PATTERN = Pattern.compile("^[A-Za-z0-9._@+-]{3,120}$");

    private BookingValidator() {}

    public static String validateSeat(String seat) {
        if (seat == null || seat.trim().isEmpty()) return "Укажите место (например, 12A)";
        String normalized = seat.trim().toUpperCase(Locale.ROOT);
        if (!SEAT_PATTERN.matcher(normalized).matches()) {
            return "Место должно быть в формате 1A–99F (например, 12A)";
        }
        return null;
    }

    public static String validatePrice(String text) {
        if (text == null || text.trim().isEmpty()) return "Укажите цену";
        try {
            BigDecimal value = new BigDecimal(text.trim().replace(',', '.'));
            if (value.compareTo(new BigDecimal("0.01")) < 0) return "Цена должна быть больше 0";
            if (value.scale() > 2) return "Не более 2 знаков после запятой";
            if (value.precision() - value.scale() > 8) return "Слишком большая цена";
            return null;
        } catch (NumberFormatException e) {
            return "Некорректный формат цены";
        }
    }

    public static BigDecimal parsePrice(String text) {
        return new BigDecimal(text.trim().replace(',', '.'));
    }

    public static List<String> parseTags(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        Set<String> unique = new LinkedHashSet<>();
        for (String part : raw.split("[,;\\s]+")) {
            String trimmed = part.trim().toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty()) unique.add(trimmed);
        }
        return new ArrayList<>(unique);
    }

    public static String joinTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) return "";
        return String.join(", ", tags);
    }

    public static String validateFlight(String number, String airline, String from, String to,
                                        String depTime, String arrTime, String aircraft,
                                        String seatsText, String priceText) {
        if (number == null || !FLIGHT_NUMBER_PATTERN.matcher(number.trim().toUpperCase(Locale.ROOT)).matches()) {
            return "Номер рейса: 2–8 латинских букв/цифр (например, SU100)";
        }
        if (airline == null || airline.trim().isEmpty()) return "Укажите авиакомпанию";
        String dep = from == null ? "" : from.trim().toUpperCase(Locale.ROOT);
        String arr = to == null ? "" : to.trim().toUpperCase(Locale.ROOT);
        if (!IATA_PATTERN.matcher(dep).matches() || !IATA_PATTERN.matcher(arr).matches()) {
            return "Коды аэропортов должны состоять из 3 латинских букв (SVO, LED)";
        }
        if (dep.equals(arr)) return "Аэропорты вылета и прилёта должны различаться";
        if (depTime == null || !DATETIME_PATTERN.matcher(depTime.trim()).matches()) {
            return "Время вылета в формате ГГГГ-ММ-ДДTЧЧ:ММ";
        }
        if (arrTime == null || !DATETIME_PATTERN.matcher(arrTime.trim()).matches()) {
            return "Время прилёта в формате ГГГГ-ММ-ДДTЧЧ:ММ";
        }
        if (aircraft == null || aircraft.trim().isEmpty()) return "Укажите тип ВС";
        try {
            int seats = Integer.parseInt(seatsText == null ? "" : seatsText.trim());
            if (seats < 1 || seats > 594) return "Количество мест должно быть от 1 до 594";
        } catch (NumberFormatException e) {
            return "Некорректное количество мест";
        }
        return validatePrice(priceText);
    }

    public static String validatePassenger(String lastName, String firstName, String birthDate,
                                           String docNumber, String email, String phone) {
        if (lastName == null || lastName.trim().isEmpty()) return "Укажите фамилию";
        if (firstName == null || firstName.trim().isEmpty()) return "Укажите имя";
        if (birthDate == null || !DATE_PATTERN.matcher(birthDate.trim()).matches()) {
            return "Дата рождения в формате ГГГГ-ММ-ДД";
        }
        if (docNumber == null || docNumber.trim().isEmpty()) return "Укажите номер документа";
        if (email == null || !email.trim().contains("@")) return "Укажите корректный email";
        if (phone == null || !PHONE_PATTERN.matcher(phone.trim()).matches()) {
            return "Укажите корректный телефон (5–20 символов)";
        }
        return null;
    }

    public static String validateLogin(String login) {
        if (login == null || !LOGIN_PATTERN.matcher(login.trim()).matches()) {
            return "Логин: 3–120 символов (латиница, цифры, . _ @ + -)";
        }
        return null;
    }

    public static String flightStatus(String key) {
        if (key == null) return "—";
        return switch (key) {
            case "SCHEDULED" -> "По расписанию";
            case "DELAYED" -> "Задержан";
            case "DEPARTED" -> "Вылетел";
            case "ARRIVED" -> "Прибыл";
            case "CANCELLED" -> "Отменён";
            default -> key;
        };
    }

    public static String documentType(String key) {
        if (key == null) return "—";
        return switch (key) {
            case "PASSPORT_RF" -> "Паспорт РФ";
            case "INTERNATIONAL_PASSPORT" -> "Загранпаспорт";
            case "BIRTH_CERTIFICATE" -> "Свид. о рождении";
            case "FOREIGN_DOCUMENT" -> "Иностранный документ";
            default -> key;
        };
    }

    public static String shortDateTime(String iso) {
        if (iso == null || iso.isEmpty()) return "—";
        String clean = iso.replace('T', ' ');
        int dot = clean.indexOf('.');
        if (dot > 0) clean = clean.substring(0, dot);
        if (clean.endsWith("Z")) clean = clean.substring(0, clean.length() - 1);
        return clean.length() > 16 ? clean.substring(0, 16) : clean;
    }

    public static String[] allowedNextStatuses(String current) {
        if (current == null) return new String[0];
        return switch (current) {
            case "CREATED" -> new String[]{"PAID", "CANCELLED"};
            case "PAID" -> new String[]{"CHECKED_IN", "CANCELLED"};
            case "CHECKED_IN" -> new String[]{"COMPLETED"};
            default -> new String[0];
        };
    }
}
