package ru.mirea.avia.android.util;
import org.junit.Test;
import static org.junit.Assert.*;
public final class PasswordValidatorTest {
    @Test public void rejectsShortPassword(){assertNotNull(PasswordValidator.validate("short","user"));}
    @Test public void acceptsComplexPassword(){assertNull(PasswordValidator.validate("Long!Password2026","user"));}
}
