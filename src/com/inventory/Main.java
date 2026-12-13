package com.inventory;

import com.inventory.api.ApiRouter;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Executors;

public final class Main {
    private static final Map<String, String> FILES = Map.of(
            "index.html", "text/html", "styles.css", "text/css", "app.js", "text/javascript");

    private Main() {}

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        var workers = Executors.newFixedThreadPool(8);
        server.setExecutor(workers);
        new ApiRouter().register(server);
        server.createContext("/", Main::serveFile);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(2);
            workers.shutdown();
        }));
        server.start();
        System.out.println("StockLedger running at http://localhost:" + server.getAddress().getPort());
    }

    private static void serveFile(HttpExchange ex) throws IOException {
        try (ex) {
            String path = ex.getRequestURI().getPath();
            String name = path.equals("/") ? "index.html" : path.substring(1);
            if (!FILES.containsKey(name) || !Files.isRegularFile(Path.of("web", name))) {
                ex.sendResponseHeaders(404, -1);
                return;
            }
            boolean head = ex.getRequestMethod().equals("HEAD");
            if (!head && !ex.getRequestMethod().equals("GET")) {
                ex.getResponseHeaders().set("Allow", "GET, HEAD");
                ex.sendResponseHeaders(405, -1);
                return;
            }
            byte[] bytes = Files.readAllBytes(Path.of("web", name));
            ex.getResponseHeaders().set("Content-Type", FILES.get(name) + "; charset=utf-8");
            ex.sendResponseHeaders(200, head ? -1 : bytes.length);
            if (!head) ex.getResponseBody().write(bytes);
        }
    }
}
