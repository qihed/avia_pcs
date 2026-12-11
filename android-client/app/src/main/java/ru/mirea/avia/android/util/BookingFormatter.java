package ru.mirea.avia.android.util;
public final class BookingFormatter {
    private BookingFormatter() {}
    public static String flight(String number, String from, String to) {
        return (number == null ? "Рейс" : number) + " · " + (from == null ? "?" : from) + " → " + (to == null ? "?" : to);
    }
}
