package com.intellibank.service;

import com.intellibank.db.BankDatabase;
import com.intellibank.model.BankAccount;
import com.intellibank.model.TransactionRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Thread-safe Banking Transaction Engine.
 * Uses canonical lock ordering on account numbers to guarantee deadlock-free concurrent transfers.
 */
public class TransactionEngine {
    private final BankDatabase db;
    private final ConcurrentHashMap<String, ReentrantLock> accountLocks = new ConcurrentHashMap<>();

    public TransactionEngine(BankDatabase db) {
        this.db = db;
    }

    private ReentrantLock lockFor(String accountNumber) {
        return accountLocks.computeIfAbsent(accountNumber, k -> new ReentrantLock());
    }

    public TransactionRecord deposit(String accountNumber, double amount) throws SQLException {
        if (amount <= 0) throw new IllegalArgumentException("Deposit amount must be positive.");
        ReentrantLock lock = lockFor(accountNumber);
        lock.lock();
        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BankAccount acc = db.findByAccountNumber(conn, accountNumber);
                if (acc == null) throw new IllegalArgumentException("Account not found: " + accountNumber);

                try (PreparedStatement upd = conn.prepareStatement("UPDATE accounts SET balance = balance + ? WHERE account_number = ?")) {
                    upd.setDouble(1, amount);
                    upd.setString(2, accountNumber);
                    upd.executeUpdate();
                }
                TransactionRecord tx = insertTx(conn, null, accountNumber, "DEPOSIT", amount, "SUCCESS");
                conn.commit();
                return tx;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } finally {
            lock.unlock();
        }
    }

    public TransactionRecord withdraw(String accountNumber, double amount) throws SQLException {
        ReentrantLock lock = lockFor(accountNumber);
        lock.lock();
        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BankAccount acc = db.findByAccountNumber(conn, accountNumber);
                if (acc == null) throw new IllegalArgumentException("Account not found: " + accountNumber);
                acc.validateWithdrawal(amount);

                try (PreparedStatement upd = conn.prepareStatement("UPDATE accounts SET balance = balance - ? WHERE account_number = ?")) {
                    upd.setDouble(1, amount);
                    upd.setString(2, accountNumber);
                    upd.executeUpdate();
                }
                TransactionRecord tx = insertTx(conn, accountNumber, null, "WITHDRAW", amount, "SUCCESS");
                conn.commit();
                return tx;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } finally {
            lock.unlock();
        }
    }

    public TransactionRecord transfer(String fromAcc, String toAcc, double amount) throws SQLException {
        if (fromAcc.equals(toAcc)) throw new IllegalArgumentException("Cannot transfer to the same account.");
        if (amount <= 0) throw new IllegalArgumentException("Transfer amount must be positive.");

        // Deadlock-free canonical lock ordering
        String firstKey = fromAcc.compareTo(toAcc) < 0 ? fromAcc : toAcc;
        String secondKey = fromAcc.compareTo(toAcc) < 0 ? toAcc : fromAcc;
        ReentrantLock firstLock = lockFor(firstKey);
        ReentrantLock secondLock = lockFor(secondKey);

        firstLock.lock();
        secondLock.lock();
        try (Connection conn = db.getConnection()) {
            conn.setAutoCommit(false);
            try {
                BankAccount source = db.findByAccountNumber(conn, fromAcc);
                BankAccount target = db.findByAccountNumber(conn, toAcc);
                if (source == null || target == null) {
                    throw new IllegalArgumentException("Source or target account not found.");
                }
                source.validateWithdrawal(amount);

                try (PreparedStatement debit = conn.prepareStatement("UPDATE accounts SET balance = balance - ? WHERE account_number = ?")) {
                    debit.setDouble(1, amount);
                    debit.setString(2, fromAcc);
                    debit.executeUpdate();
                }
                try (PreparedStatement credit = conn.prepareStatement("UPDATE accounts SET balance = balance + ? WHERE account_number = ?")) {
                    credit.setDouble(1, amount);
                    credit.setString(2, toAcc);
                    credit.executeUpdate();
                }
                TransactionRecord tx = insertTx(conn, fromAcc, toAcc, "TRANSFER", amount, "SUCCESS");
                conn.commit();
                return tx;
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } finally {
            secondLock.unlock();
            firstLock.unlock();
        }
    }

    private TransactionRecord insertTx(Connection conn, String from, String to, String type, double amount, String status)
            throws SQLException {
        String ref = "TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String now = Instant.now().toString();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO transactions (tx_ref, from_account, to_account, tx_type, amount, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, ref);
            ps.setString(2, from);
            ps.setString(3, to);
            ps.setString(4, type);
            ps.setDouble(5, amount);
            ps.setString(6, status);
            ps.setString(7, now);
            ps.executeUpdate();
        }
        return new TransactionRecord(0, ref, from, to, type, amount, status, now);
    }
}
