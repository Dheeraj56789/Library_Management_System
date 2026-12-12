package com.librasphere.validation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IsbnValidatorTest {

    private final IsbnValidator validator = new IsbnValidator();

    @Test
    void acceptsValidIsbn13WithAndWithoutHyphens() {
        assertTrue(validator.isValid("9781449373320", null));
        assertTrue(validator.isValid("978-0-13-468599-1", null));
    }

    @Test
    void acceptsValidIsbn10IncludingXCheckDigit() {
        assertTrue(validator.isValid("0306406152", null));
        assertTrue(validator.isValid("043942089X", null));
    }

    @Test
    void rejectsInvalidCheckDigitOrLength() {
        assertFalse(validator.isValid("9781449373329", null));
        assertFalse(validator.isValid("12345", null));
        assertFalse(validator.isValid("978-0-13-468599-X", null));
    }
}
