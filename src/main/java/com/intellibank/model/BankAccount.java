package com.intellibank.model;

public abstract class BankAccount {
    private final int id;
    private final String accountNumber;
    private final String holderName;
    private final String accountType;
    private double balance;

    protected BankAccount(int id, String accountNumber, String holderName, String accountType, double balance) {
        this.id = id;
        this.accountNumber = accountNumber;
        this.holderName = holderName;
        this.accountType = accountType;
        this.balance = balance;
    }

    public abstract double getMinimumAllowedBalance();

    public void validateWithdrawal(double amount) {
        if (amount <= 0) throw new IllegalArgumentException("Amount must be positive.");
        if (balance - amount < getMinimumAllowedBalance()) {
            throw new InsufficientFundsException("Insufficient funds in " + accountNumber + " (min allowed: " + getMinimumAllowedBalance() + ")");
        }
    }

    public int getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public String getHolderName() { return holderName; }
    public String getAccountType() { return accountType; }
    public double getBalance() { return balance; }
    public void setBalance(double balance) { this.balance = balance; }
}
