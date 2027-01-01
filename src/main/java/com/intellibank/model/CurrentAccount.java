package com.intellibank.model;

public class CurrentAccount extends BankAccount {
    public CurrentAccount(int id, String accountNumber, String holderName, double balance) {
        super(id, accountNumber, holderName, "CURRENT", balance);
    }

    @Override
    public double getMinimumAllowedBalance() {
        return -500.0; // $500 overdraft facility
    }
}
