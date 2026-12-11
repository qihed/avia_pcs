package ru.mirea.avia.android.util;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/** Чистая Java, удобна для unit-тестирования без Android. */
public final class AnalyticsFormatter {
    private AnalyticsFormatter() {}
    public static String money(BigDecimal amount) {
        if (amount == null) return "—";
        NumberFormat format = NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-RU"));
        format.setMinimumFractionDigits(0);
        format.setMaximumFractionDigits(2);
        return format.format(amount) + " ₽";
    }
    public static int percent(long amount, long total) {
        if (total <= 0) return 0;
        return (int) Math.max(0, Math.min(100, Math.round(100.0 * amount / total)));
    }
    public static String status(String key) {
        if (key == null) return "—";
        return switch (key) {
            case "CREATED" -> "Создано";
            case "PAID" -> "Оплачено";
            case "CHECKED_IN" -> "Регистрация";
            case "COMPLETED" -> "Завершено";
            case "CANCELLED" -> "Отменено";
            case "EXPIRED" -> "Истекло";
            default -> key;
        };
    }
    public static String fare(String key) {
        if (key == null) return "—";
        return switch (key) {
            case "ECONOMY" -> "Эконом";
            case "COMFORT" -> "Комфорт";
            case "BUSINESS" -> "Бизнес";
            default -> key;
        };
    }
    public static String urgency(String key) {
        if (key == null) return "—";
        return switch(key) {
            case "NONE" -> "Нет";
            case "LOW" -> "Низкая";
            case "MEDIUM" -> "Средняя";
            case "HIGH" -> "Высокая";
            case "CRITICAL" -> "Критическая";
            default -> key;
        };
    }
}
