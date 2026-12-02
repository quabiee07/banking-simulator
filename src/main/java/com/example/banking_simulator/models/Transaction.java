package com.example.banking_simulator.models;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Transaction(long transactionId, int accountId, TransactionType type, BigDecimal amount,
                          BigDecimal balanceAfter, LocalDateTime transactionTime) {
}


