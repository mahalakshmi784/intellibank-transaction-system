package com.intellibank.db;

import com.intellibank.model.*;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class BankDatabase {
    private final String jdbcUrl;

    public BankDatabase(String dbPath) {
        this.jdbcUrl = "jdbc:sqlite:" + dbPath;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    public void initialize() throws SQLException {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS accounts (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    account_number TEXT NOT NULL UNIQUE,
                    holder_name TEXT NOT NULL,
                    account_type TEXT NOT NULL CHECK(account_type IN ('SAVINGS', 'CURRENT')),
                    balance REAL NOT NULL
                )
            """);
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS transactions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    tx_ref TEXT NOT NULL UNIQUE,
                    from_account TEXT,
                    to_account TEXT,
                    tx_type TEXT NOT NULL CHECK(tx_type IN ('DEPOSIT', 'WITHDRAW', 'TRANSFER')),
                    amount REAL NOT NULL,
                    status TEXT NOT NULL,
                    created_at TEXT NOT NULL
                )
            """);
        }
        seedIfEmpty();
    }

    private void seedIfEmpty() throws SQLException {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM accounts")) {
            if (rs.next() && rs.getInt(1) > 0) return;
        }
        createAccount("IB-1001", "Mahalakshmi Ch", "SAVINGS", 5000.0);
        createAccount("IB-1002", "Arjun Reddy", "CURRENT", 3500.0);
        createAccount("IB-1003", "Divya Menon", "SAVINGS", 2200.0);
    }

    public void createAccount(String accNum, String holder, String type, double initialBalance) throws SQLException {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO accounts (account_number, holder_name, account_type, balance) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, accNum);
            ps.setString(2, holder);
            ps.setString(3, type.toUpperCase());
            ps.setDouble(4, initialBalance);
            ps.executeUpdate();
        }
    }

    public List<BankAccount> getAllAccounts() throws SQLException {
        List<BankAccount> list = new ArrayList<>();
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM accounts ORDER BY id")) {
            while (rs.next()) {
                list.add(mapAccount(rs));
            }
        }
        return list;
    }

    public BankAccount findByAccountNumber(Connection conn, String accNum) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM accounts WHERE account_number = ?")) {
            ps.setString(1, accNum);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapAccount(rs) : null;
            }
        }
    }

    public List<TransactionRecord> getRecentTransactions() throws SQLException {
        List<TransactionRecord> list = new ArrayList<>();
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM transactions ORDER BY id DESC LIMIT 50")) {
            while (rs.next()) {
                list.add(new TransactionRecord(
                        rs.getInt("id"),
                        rs.getString("tx_ref"),
                        rs.getString("from_account"),
                        rs.getString("to_account"),
                        rs.getString("tx_type"),
                        rs.getDouble("amount"),
                        rs.getString("status"),
                        rs.getString("created_at")
                ));
            }
        }
        return list;
    }

    private BankAccount mapAccount(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String num = rs.getString("account_number");
        String holder = rs.getString("holder_name");
        String type = rs.getString("account_type");
        double bal = rs.getDouble("balance");
        return "CURRENT".equalsIgnoreCase(type)
                ? new CurrentAccount(id, num, holder, bal)
                : new SavingsAccount(id, num, holder, bal);
    }
}
