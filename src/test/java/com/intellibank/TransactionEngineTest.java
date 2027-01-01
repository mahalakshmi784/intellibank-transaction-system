package com.intellibank;

import com.intellibank.db.BankDatabase;
import com.intellibank.model.BankAccount;
import com.intellibank.service.TransactionEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class TransactionEngineTest {

    @TempDir
    Path tempDir;

    @Test
    void deadlockFreeConcurrentTransfersPreserveTotalBalance() throws Exception {
        BankDatabase db = new BankDatabase(tempDir.resolve("bank.db").toString());
        db.initialize();
        TransactionEngine engine = new TransactionEngine(db);

        double initialTotal = db.getAllAccounts().stream().mapToDouble(BankAccount::getBalance).sum();

        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < 20; i++) {
            final boolean dir = (i % 2 == 0);
            futures.add(pool.submit(() -> {
                gate.await();
                if (dir) {
                    engine.transfer("IB-1001", "IB-1002", 25.0);
                } else {
                    engine.transfer("IB-1002", "IB-1001", 25.0);
                }
                return null;
            }));
        }
        gate.countDown();
        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }
        pool.shutdown();

        double finalTotal = db.getAllAccounts().stream().mapToDouble(BankAccount::getBalance).sum();
        assertEquals(initialTotal, finalTotal, 0.001);
    }
}
