package com.example.banking_simulator.models;

import java.math.BigDecimal;


public record Account(int accountId, String accountNumber, String customerName, BigDecimal balance) {

    /**
     * Shows only the last four digits, e.g. "•••• •••• 0401".
     */
    public String getMaskedAccountNumber() {
        String n = accountNumber == null ? "" : accountNumber;
        if (n.length() <= 4) {
            return n;
        }
        return "•••• •••• " + n.substring(n.length() - 4);
    }

    public Account withBalance(BigDecimal newBalance) {
        return new Account(accountId, accountNumber, customerName, newBalance);
    }
}
