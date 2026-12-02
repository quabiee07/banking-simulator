package com.example.banking_simulator.dao;

import com.example.banking_simulator.models.Transaction;
import com.example.banking_simulator.models.TransactionType;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TransactionDao {
    private final static String INSERT_TRANSACTION = "INSERT INTO transactions (account_id, transaction_type, amount, balance_after) "
            + "VALUES (?, ?, ?, ?)";
    private final static String SELECT_TRANSACTIONS = "SELECT transaction_id, account_id, transaction_type, amount, balance_after, transaction_time "
            + "FROM transactions WHERE account_id = ? "
            + "ORDER BY transaction_time DESC, transaction_id DESC";


    public long insertTransaction(Connection connection, int accountId, TransactionType type, BigDecimal amount, BigDecimal balanceAfter) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_TRANSACTION, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, accountId);
            statement.setString(2, type.name());
            statement.setBigDecimal(3, amount);
            statement.setBigDecimal(4, balanceAfter);
            statement.executeUpdate();
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getLong(1);
                }
                throw new SQLException("No transaction ID was generated");
            }
        }
    }

    public List<Transaction> getTransactions(int accountId) throws SQLException {
        List<Transaction> list = new ArrayList<>();
        try (Connection dbConnect = DatabaseConfig.getConnection();
             PreparedStatement statement = dbConnect.prepareStatement(SELECT_TRANSACTIONS)) {
            statement.setInt(1, accountId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    list.add(new Transaction(
                            resultSet.getLong("transaction_id"),
                            resultSet.getInt("account_id"),
                            TransactionType.valueOf(resultSet.getString("transaction_type")),
                            resultSet.getBigDecimal("amount"),
                            resultSet.getBigDecimal("balance_after"),
                            resultSet.getTimestamp("transaction_time").toLocalDateTime())
                    );
                }
            }
        }
        return list;

    }

}
