package com.ironpulse.app.logic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ProfileValidatorTest {

    @Test
    public void validProfileIsNormalized() {
        ProfileValidator.Result result = ProfileValidator.validate("  Alex   Morgan  ", " 24 ", " Alex.Morgan@Example.COM ");
        assertTrue(result.isValid());
        assertEquals("Alex Morgan", result.fullName);
        assertEquals(24, result.age);
        assertEquals("alex.morgan@example.com", result.email);
        assertNull(result.nameError);
        assertNull(result.ageError);
        assertNull(result.emailError);
    }

    @Test
    public void ageBoundariesAreInclusive() {
        assertTrue(ProfileValidator.validate("A B", "8", "a@b.co").isValid());
        assertTrue(ProfileValidator.validate("A B", "100", "a@b.co").isValid());
        assertNotNull(ProfileValidator.validate("A B", "7", "a@b.co").ageError);
        assertNotNull(ProfileValidator.validate("A B", "101", "a@b.co").ageError);
        assertNotNull(ProfileValidator.validate("A B", "abc", "a@b.co").ageError);
        assertNotNull(ProfileValidator.validate("A B", "12.5", "a@b.co").ageError);
    }

    @Test
    public void blankAndBadFieldsGiveClearErrors() {
        ProfileValidator.Result empty = ProfileValidator.validate("", "", "");
        assertFalse(empty.isValid());
        assertNotNull(empty.nameError);
        assertNotNull(empty.ageError);
        assertNotNull(empty.emailError);

        assertNotNull(ProfileValidator.validate("A", "20", "x@y.co").nameError);
        assertNotNull(ProfileValidator.validate("12345", "20", "x@y.co").nameError);
        assertNotNull(ProfileValidator.validate("Alex", "20", "not-an-email").emailError);
        assertNotNull(ProfileValidator.validate("Alex", "20", "a@b").emailError);
        assertNotNull(ProfileValidator.validate("Alex", "20", "a b@c.com").emailError);
    }

    @Test
    public void acceptsLongAndInternationalNames() {
        assertTrue(ProfileValidator.validate("Mohammed Abdulrahman Al-Tunisi", "31", "m@example.org").isValid());
        assertTrue(ProfileValidator.validate("أحمد علي", "22", "ahmed@example.com").isValid());
        assertFalse(ProfileValidator.validate("This name is deliberately made far too long for the profile form to accept safely", "22", "a@b.co").isValid());
    }
}
