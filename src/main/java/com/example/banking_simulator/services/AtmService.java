package com.example.banking_simulator.services;

import com.example.banking_simulator.dao.AccountDao;
import com.example.banking_simulator.dao.DatabaseConfig;
import com.example.banking_simulator.dao.TransactionDao;
import com.example.banking_simulator.exceptions.AtmException;
import com.example.banking_simulator.exceptions.InsufficientFundsException;
import com.example.banking_simulator.exceptions.ValidationException;
import com.example.banking_simulator.models.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class AtmService {
    private static final String DB_ERROR = "The bank database is unavailable right now. Please try again later.";

    private final AccountDao accountDao = new AccountDao();
    private final TransactionDao transactionDao = new TransactionDao();

    /**
     * This method returns the account if the PIN matches; empty otherwise (this is the same result for unknown account or wrong PIN).
     */
    public Optional<Account> authenticateUser(String accountNumber, String pin) throws AtmException {
        InputValidator.validateLogin(accountNumber, pin);
        try {
            Optional<UserCredential> credential = accountDao.getAccountByAccountNo(accountNumber.trim());
            if (credential.isPresent() && PinHashService.verify(pin, credential.get().pinHash())) {
                return Optional.of(credential.get().account());
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new AtmException(DB_ERROR, e);
        }

    }

    public Account refreshAccount(int accountId) throws AtmException {
        try {
            return accountDao.getAccountById(accountId).orElseThrow(() -> new AtmException("Account not found"));
        } catch (SQLException e) {
            throw new AtmException(DB_ERROR, e);
        }
    }

    public List<Transaction> getHistory(int accountId) throws AtmException {
        try {
            return transactionDao.getTransactions(accountId);
        } catch (SQLException e) {
            throw new AtmException(DB_ERROR, e);
        }
    }

    public TransactionResult withdrawMoney(int accountId, BigDecimal amount) throws AtmException {
        return processTransaction(accountId, TransactionType.WITHDRAWAL, amount);
    }

    public TransactionResult depositMoney(int accountId, BigDecimal amount) throws AtmException {
        return processTransaction(accountId, TransactionType.DEPOSIT, amount);
    }

    /**
     * What this method:
     * 1. DB connection with auto-commit OFF
     * 2. SELECT balance ... FOR UPDATE  (locks the row; concurrent requests wait here)
     * 3. validate account exists / sufficient funds
     * 4. UPDATE balance
     * 5. INSERT history row with balance_after
     * 6. COMMIT, or ROLLBACK on any failure
     * Because the balance check (3) happens on a row this transaction has locked,
     * no other transaction can change the balance between the check and the update.
     */
    private TransactionResult processTransaction(int accountId, TransactionType type, BigDecimal amount) throws AtmException {
        if (amount == null || amount.signum() <= 0 || amount.scale() > 2) {
            throw new ValidationException("Amount must be a positive number with at most two decimal places");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
        try (Connection db = DatabaseConfig.getConnection()) {
            db.setAutoCommit(false);

            try {

                BigDecimal currentProcess = accountDao.lockBalanceForUpdate(db, accountId)
                        .orElseThrow(() -> new AtmException("Account not found"));
                simulateSlowProcessing();

                BigDecimal newBalance;
                if (type == TransactionType.WITHDRAWAL) {
                    if (amount.compareTo(currentProcess) > 0) {
                        throw new InsufficientFundsException(amount, currentProcess);
                    }
                    newBalance = currentProcess.subtract(amount);
                } else {
                    newBalance = currentProcess.add(amount);
                }

                accountDao.updateBalance(db, accountId, newBalance);
                long transactionID = transactionDao.insertTransaction(db, accountId, type, amount, newBalance);
                db.commit();
                return new TransactionResult(transactionID, type, amount, newBalance);

            } catch (AtmException | SQLException | RuntimeException e) {
                rollbackQuietly(db);
                if (e instanceof AtmException atmException) {
                    throw atmException;
                }
                if (e instanceof SQLException sqlException) {
                    throw new AtmException(DB_ERROR, sqlException);
                }
                throw (RuntimeException) e;
            }
        } catch (SQLException e) {
            throw new AtmException(DB_ERROR, e);
        }
    }

    private static void simulateSlowProcessing() {
        long ms = DatabaseConfig.simulatedDelayMillis();
        if (ms > 0) {
            try {
                Thread.sleep(ms);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void rollbackQuietly(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ex) {
            System.err.println("Rollback failed: " + ex.getMessage());
        }
    }
}
