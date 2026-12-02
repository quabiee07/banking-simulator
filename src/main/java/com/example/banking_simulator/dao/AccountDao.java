package com.example.banking_simulator.dao;

import com.example.banking_simulator.models.Account;
import com.example.banking_simulator.models.UserCredential;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class AccountDao {
    private final static String SELECT_ACCOUNT_BY_ACCOUNT_NUMBER = "SELECT account_id, account_number, customer_name, pin_hash, balance FROM accounts WHERE account_number = ?";
    private final static String SELECT_ACCOUNT_BY_ID = "SELECT account_id, account_number, customer_name, balance FROM accounts WHERE account_id = ?";
    private final static String SELECT_UPDATE_LOCK = "SELECT balance FROM accounts WHERE account_id = ? FOR UPDATE";
    private final static String SELECT_UPDATE_BALANCE = "UPDATE accounts SET balance = ? WHERE account_id = ?";

    public Optional<UserCredential> getAccountByAccountNo(String accountNumber) throws SQLException {
        try (Connection dbConnect = DatabaseConfig.getConnection();
             PreparedStatement statement = dbConnect.prepareStatement(SELECT_ACCOUNT_BY_ACCOUNT_NUMBER)) {
            statement.setString(1, accountNumber);
            ResultSet resultSet = statement.executeQuery();
            if (resultSet.next()) {
                return Optional.of(new UserCredential(mapAccount(resultSet), resultSet.getString("pin_hash")));
            }
            return Optional.empty();
        }
    }

    public Optional<Account> getAccountById(int accountId) throws SQLException {
        try (Connection dbConnect = DatabaseConfig.getConnection();
             PreparedStatement statement = dbConnect.prepareStatement(SELECT_ACCOUNT_BY_ID)) {
            statement.setInt(1, accountId);
            ResultSet resultSet = statement.executeQuery();
            if (resultSet.next()) {
                return Optional.of(mapAccount(resultSet));
            }
            return Optional.empty();
        }
    }

    public Optional<BigDecimal> lockBalanceForUpdate(Connection connection, int accountId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_UPDATE_LOCK)) {
            statement.setInt(1, accountId);
            ResultSet resultSet = statement.executeQuery();
            if (resultSet.next()) {
                return Optional.of(resultSet.getBigDecimal("balance"));
            }
            return Optional.empty();
        }
    }

    public void updateBalance(Connection connection, int accountId, BigDecimal newBalance) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_UPDATE_BALANCE)) {
            statement.setBigDecimal(1, newBalance);
            statement.setInt(2, accountId);

            if (statement.executeUpdate() != 1) {
                throw new SQLException("Account with ID" + accountId + " was not updated.");
            }
        }
    }

    private static Account mapAccount(ResultSet result) throws SQLException {
        return new Account(
                result.getInt("account_id"),
                result.getString("account_number"),
                result.getString("customer_name"),
                result.getBigDecimal("balance"));
    }
}
