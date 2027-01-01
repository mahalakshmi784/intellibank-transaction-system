package com.intellibank.model;

public class SavingsAccount extends BankAccount {
    public SavingsAccount(int id, String accountNumber, String holderName, double balance) {
        super(id, accountNumber, holderName, "SAVINGS", balance);
    }

    @Override
    public double getMinimumAllowedBalance() {
        return 100.0;
    }
}
