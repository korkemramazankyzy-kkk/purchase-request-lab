
package com.example.purchase.client;

import com.example.purchase.domain.DownstreamUnavailable;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

class HttpPurchaseOrderGatewayTest {

    @Test
    void timeoutBecomesDownstreamUnavailable() throws IOException {
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        server.createContext("/budget/check", exchange -> {
            try {
                Thread.sleep(1000);
                exchange.sendResponseHeaders(204, -1);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });

        server.start();

        try {
            HttpPurchaseOrderGateway gateway = createGateway(server);

            assertThrows(
                    DownstreamUnavailable.class,
                    () -> gateway.submit("PR-TIMEOUT")
            );
        } finally {
            server.stop(0);
        }
    }

    @Test
    void serviceUnavailableIsNotRetried() throws IOException {
        AtomicInteger requestCount = new AtomicInteger();

        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        server.createContext("/budget/check", exchange -> {
            requestCount.incrementAndGet();
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });

        server.start();

        try {
            HttpPurchaseOrderGateway gateway = createGateway(server);

            assertThrows(
                    DownstreamUnavailable.class,
                    () -> gateway.submit("PR-503")
            );

            assertEquals(1, requestCount.get());
        } finally {
            server.stop(0);
        }
    }

    private HttpPurchaseOrderGateway createGateway(HttpServer server) {
        SimpleClientHttpRequestFactory factory =
                new SimpleClientHttpRequestFactory();

        factory.setConnectTimeout(Duration.ofMillis(200));
        factory.setReadTimeout(Duration.ofMillis(200));

        RestClient restClient = RestClient.builder()
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .requestFactory(factory)
                .build();

        return new HttpPurchaseOrderGateway(restClient);
    }
}

