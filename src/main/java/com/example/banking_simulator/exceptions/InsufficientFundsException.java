package com.example.banking_simulator.exceptions;

import java.math.BigDecimal;

public class InsufficientFundsException extends AtmException {

    public InsufficientFundsException(BigDecimal requested, BigDecimal available) {
        super("Insufficient funds. Amount Requested $" + requested.toPlainString()
                + " but available balance is $" + available.toPlainString() + ".");
    }
}