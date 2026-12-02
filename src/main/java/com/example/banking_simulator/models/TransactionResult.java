package com.example.banking_simulator.models;

import java.math.BigDecimal;

/** this is returned by a successful deposit or withdrawal. */
public record TransactionResult(long transactionId, TransactionType type,
                                BigDecimal amount, BigDecimal newBalance) {
}
