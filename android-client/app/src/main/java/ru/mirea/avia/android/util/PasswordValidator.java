package ru.mirea.avia.android.util;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
/** Клиентская проверка правил серверного PasswordPolicy: 10 символов, максимум 72 байта. */
public final class PasswordValidator {
    private PasswordValidator() {}
    public static String validate(String password, String login) {
        if(password==null || password.length()<10) return "Минимум 10 символов";
        if(password.getBytes(StandardCharsets.UTF_8).length>72) return "Максимум 72 байта";
        if(password.chars().noneMatch(Character::isUpperCase) || password.chars().noneMatch(Character::isLowerCase)
                || password.chars().noneMatch(Character::isDigit)
                || password.chars().allMatch(Character::isLetterOrDigit)) {
            return "Нужны заглавная и строчная буквы, цифра и специальный символ";
        }
        if(password.chars().anyMatch(Character::isWhitespace)) return "Пробелы запрещены";
        if(login!=null) {
            String key=login.contains("@")?login.substring(0,login.indexOf('@')):login;
            if(key.length()>=3 && password.toLowerCase(Locale.ROOT).contains(key.toLowerCase(Locale.ROOT)))
                return "Пароль не должен содержать логин";
        }
        return null;
    }
}
