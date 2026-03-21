package com.microspringboot.Tarea;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.sun.net.httpserver.HttpServer;

public class Microspringboot {

    static Map<String, Method> controllerMethods = new HashMap<>();

    public static void main(String[] args) throws Exception {
        int port = 6000;
        String portEnv = System.getenv("PORT");
        if (portEnv != null) {
            port = Integer.parseInt(portEnv);
        }
        String controllerClass = args.length > 0 ? args[0] : "com.microspringboot.Tarea.HelloController";

        System.out.println("MicroSpringBoot starting...");
        System.out.println("Loading controller: " + controllerClass);

        Class<?> c = Class.forName(controllerClass);

        if (c.isAnnotationPresent(RestController.class)) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.isAnnotationPresent(GetMapping.class)) {
                    GetMapping a = m.getAnnotation(GetMapping.class);
                    controllerMethods.put(a.value(), m);
                    System.out.println("  Mapped GET " + a.value() + " -> " + m.getName() + "()");
                }
            }
        }

        // Thread pool for concurrent request handling
        ExecutorService threadPool = Executors.newFixedThreadPool(10);

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.setExecutor(threadPool);

        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getQuery();
            String response;
            int statusCode;

            Method method = controllerMethods.get(path);
            if (method != null) {
                try {
                    if (method.getParameterCount() == 1 && method.getParameterTypes()[0] == String.class) {
                        String paramValue = null;
                        if (query != null) {
                            for (String param : query.split("&")) {
                                String[] kv = param.split("=", 2);
                                if (kv.length == 2) {
                                    paramValue = kv[1];
                                    break;
                                }
                            }
                        }
                        response = String.valueOf(method.invoke(null, paramValue));
                    } else {
                        response = String.valueOf(method.invoke(null));
                    }
                    statusCode = 200;
                } catch (Exception e) {
                    response = "Internal Server Error: " + e.getMessage();
                    statusCode = 500;
                }
            } else {
                response = "404 Not Found: " + path;
                statusCode = 404;
            }

            String threadName = Thread.currentThread().getName();
            System.out.println("[" + threadName + "] " + exchange.getRequestMethod() + " " + path + " -> " + statusCode);

            exchange.sendResponseHeaders(statusCode, response.getBytes().length);
            OutputStream os = exchange.getResponseBody();
            os.write(response.getBytes());
            os.close();
        });

        // Graceful shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down MicroSpringBoot gracefully...");
            server.stop(1);
            threadPool.shutdown();
            try {
                if (!threadPool.awaitTermination(5, TimeUnit.SECONDS)) {
                    threadPool.shutdownNow();
                }
            } catch (InterruptedException e) {
                threadPool.shutdownNow();
            }
            System.out.println("MicroSpringBoot stopped.");
        }));

        server.start();
        System.out.println("MicroSpringBoot started on port " + port);
        System.out.println("Endpoints available:");
        for (String path : controllerMethods.keySet()) {
            System.out.println("  http://localhost:" + port + path);
        }
    }
}
