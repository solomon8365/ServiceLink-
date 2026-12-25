package com.servicelink.app;

import com.servicelink.app.utils.ValidationUtils;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Unit tests for Stage 2 form validation helpers.
 */
public class ValidationUtilsTest {

    @Test
    public void validationHelpers_behaveCorrectly() {
        assertTrue(ValidationUtils.isValidName("Alex Morgan"));
        assertFalse(ValidationUtils.isValidName("A"));

        assertTrue(ValidationUtils.isValidUsername("Alex.Morgan"));
        assertTrue(ValidationUtils.isValidUsername("abebe_01"));
        assertFalse(ValidationUtils.isValidUsername("ab"));
        assertFalse(ValidationUtils.isValidUsername("alex@example.com"));
        assertFalse(ValidationUtils.isValidUsername("alex..morgan"));

        assertTrue(ValidationUtils.isValidEmail("alex.morgan@servicelink.demo"));
        assertFalse(ValidationUtils.isValidEmail("invalid-email"));

        assertTrue(ValidationUtils.isValidPhone("+1 555 234 5678"));
        assertFalse(ValidationUtils.isValidPhone("12345"));

        assertTrue(ValidationUtils.isValidPassword("secret123"));
        assertFalse(ValidationUtils.isValidPassword("123"));

        assertTrue(ValidationUtils.doPasswordsMatch("secret123", "secret123"));
        assertFalse(ValidationUtils.doPasswordsMatch("secret123", "other123"));

        assertTrue(ValidationUtils.isNonEmpty("2026-12-18"));
        assertFalse(ValidationUtils.isNonEmpty("   "));
    }
}
