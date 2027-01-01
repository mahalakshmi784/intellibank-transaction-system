package com.intellibank;

import com.intellibank.db.BankDatabase;
import com.intellibank.server.BankServer;
import com.intellibank.service.TransactionEngine;

public class Main {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getProperty("port", "8085"));
        BankDatabase db = new BankDatabase("intellibank.db");
        db.initialize();

        TransactionEngine engine = new TransactionEngine(db);
        BankServer server = new BankServer(port, db, engine);
        server.start();
        System.out.println("IntelliBank Transaction System running at http://localhost:" + port);
    }
}
