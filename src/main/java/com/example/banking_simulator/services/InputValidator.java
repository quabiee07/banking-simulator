package com.example.banking_simulator.services;

import com.example.banking_simulator.exceptions.ValidationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/** Validation for user-typed values. Runs before any database work. */
public final class InputValidator {

    /** Digits, optionally followed by a dot and one or two digits. No sign, no exponent, no commas. */
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");
    private static final Pattern ACCOUNT_NUMBER = Pattern.compile("\\d{6,20}");
    private static final Pattern PIN = Pattern.compile("\\d{4,6}");

    /** Upper limit per transaction; keeps values well inside DECIMAL(12,2). */
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000.00");

    private InputValidator() {
    }

    public static BigDecimal parseAmount(String text) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) {
            throw new ValidationException("Please enter an amount.");
        }
        if (s.startsWith("-")) {
            throw new ValidationException("Amount must be greater than zero.");
        }
        if (s.matches("\\d+\\.\\d{3,}")) {
            throw new ValidationException("Amount can have at most two decimal places.");
        }
        if (!AMOUNT.matcher(s).matches()) {
            throw new ValidationException("Enter a valid amount, for example 50 or 50.25.");
        }
        BigDecimal amount = new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0) {
            throw new ValidationException("Amount must be greater than zero.");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new ValidationException("Amount cannot exceed $1,000,000.00 per transaction.");
        }
        return amount;
    }

    public static void validateLogin(String accountNumber, String pin) {
        boolean noAccount = accountNumber == null || accountNumber.isBlank();
        boolean noPin = pin == null || pin.isEmpty();
        if (noAccount && noPin) {
            throw new ValidationException("Please enter your account number and PIN.");
        }
        if (noAccount) {
            throw new ValidationException("Please enter your account number.");
        }
        if (noPin) {
            throw new ValidationException("Please enter your PIN.");
        }
        if (!ACCOUNT_NUMBER.matcher(accountNumber.trim()).matches()) {
            throw new ValidationException("Account number must contain digits only.");
        }
        if (!PIN.matcher(pin).matches()) {
            throw new ValidationException("PIN must be 4 to 6 digits.");
        }
    }
}