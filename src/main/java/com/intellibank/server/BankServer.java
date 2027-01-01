package com.intellibank.server;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.intellibank.db.BankDatabase;
import com.intellibank.service.TransactionEngine;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;

public class BankServer {
    private final HttpServer server;
    private final BankDatabase db;
    private final TransactionEngine engine;
    private final Gson gson = new Gson();

    public BankServer(int port, BankDatabase db, TransactionEngine engine) throws IOException {
        this.db = db;
        this.engine = engine;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/api/accounts", this::handleAccounts);
        server.createContext("/api/transactions", this::handleTransactions);
        server.createContext("/api/deposit", this::handleDeposit);
        server.createContext("/api/withdraw", this::handleWithdraw);
        server.createContext("/api/transfer", this::handleTransfer);
        server.createContext("/", this::handleStatic);
    }

    public void start() { server.start(); }

    private void handleAccounts(HttpExchange ex) throws IOException {
        try {
            if ("GET".equalsIgnoreCase(ex.getRequestMethod())) {
                sendJson(ex, 200, Map.of("accounts", db.getAllAccounts()));
            } else if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                JsonObject json = gson.fromJson(body, JsonObject.class);
                db.createAccount(
                        json.get("accountNumber").getAsString(),
                        json.get("holderName").getAsString(),
                        json.get("accountType").getAsString(),
                        json.get("balance").getAsDouble()
                );
                sendJson(ex, 201, Map.of("status", "CREATED"));
            } else {
                sendJson(ex, 405, Map.of("error", "Method not allowed"));
            }
        } catch (Exception e) {
            sendJson(ex, 400, Map.of("error", e.getMessage()));
        }
    }

    private void handleTransactions(HttpExchange ex) throws IOException {
        try {
            sendJson(ex, 200, Map.of("transactions", db.getRecentTransactions()));
        } catch (Exception e) {
            sendJson(ex, 500, Map.of("error", e.getMessage()));
        }
    }

    private void handleDeposit(HttpExchange ex) throws IOException {
        try {
            JsonObject json = gson.fromJson(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
            var tx = engine.deposit(json.get("accountNumber").getAsString(), json.get("amount").getAsDouble());
            sendJson(ex, 200, Map.of("transaction", tx));
        } catch (Exception e) {
            sendJson(ex, 400, Map.of("error", e.getMessage()));
        }
    }

    private void handleWithdraw(HttpExchange ex) throws IOException {
        try {
            JsonObject json = gson.fromJson(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
            var tx = engine.withdraw(json.get("accountNumber").getAsString(), json.get("amount").getAsDouble());
            sendJson(ex, 200, Map.of("transaction", tx));
        } catch (Exception e) {
            sendJson(ex, 400, Map.of("error", e.getMessage()));
        }
    }

    private void handleTransfer(HttpExchange ex) throws IOException {
        try {
            JsonObject json = gson.fromJson(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
            var tx = engine.transfer(json.get("fromAccount").getAsString(), json.get("toAccount").getAsString(), json.get("amount").getAsDouble());
            sendJson(ex, 200, Map.of("transaction", tx));
        } catch (Exception e) {
            sendJson(ex, 400, Map.of("error", e.getMessage()));
        }
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if ("/".equals(path)) path = "/index.html";
        try (InputStream is = getClass().getResourceAsStream("/public" + path)) {
            if (is == null) {
                byte[] nf = "404 Not Found".getBytes(StandardCharsets.UTF_8);
                ex.sendResponseHeaders(404, nf.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(nf); }
                return;
            }
            byte[] bytes = is.readAllBytes();
            ex.getResponseHeaders().set("Content-Type", path.endsWith(".css") ? "text/css" : path.endsWith(".js") ? "application/javascript" : "text/html");
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        }
    }

    private void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = gson.toJson(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }
}
