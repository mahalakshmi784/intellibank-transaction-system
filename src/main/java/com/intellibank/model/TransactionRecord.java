package com.intellibank.model;

public record TransactionRecord(
        int id,
        String txRef,
        String fromAccount,
        String toAccount,
        String txType,
        double amount,
        String status,
        String createdAt
) {}
