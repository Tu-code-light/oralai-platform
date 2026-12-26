package com.oralai.exam.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.oralai.exam.domain.AcademicServiceUnavailableException;
import com.oralai.exam.domain.SubjectNotFoundException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

class AcademicSubjectHttpAdapterTest {
    @Test
    void performsAuthenticatedHttpSubjectLookup() throws Exception {
        AtomicReference<String> authorization = new AtomicReference<>();
        HttpServer server = server(exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            respond(exchange, 200);
        });
        try {
            adapter(server, Duration.ofSeconds(2)).requireExists(UUID.randomUUID());
            assertEquals("Bearer service-access-token", authorization.get());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void mapsSubjectNotFoundAndUpstreamErrors() throws Exception {
        HttpServer notFound = server(exchange -> respond(exchange, 404));
        try {
            assertThrows(
                    SubjectNotFoundException.class,
                    () -> adapter(notFound, Duration.ofSeconds(2)).requireExists(UUID.randomUUID()));
        } finally {
            notFound.stop(0);
        }

        HttpServer unavailable = server(exchange -> respond(exchange, 503));
        try {
            AcademicServiceUnavailableException exception = assertThrows(
                    AcademicServiceUnavailableException.class,
                    () -> adapter(unavailable, Duration.ofSeconds(2)).requireExists(UUID.randomUUID()));
            assertTrue(!exception.isTimeout());
        } finally {
            unavailable.stop(0);
        }
    }

    @Test
    void mapsHttpReadTimeout() throws Exception {
        HttpServer slow = server(exchange -> {
            try {
                Thread.sleep(300);
                respond(exchange, 200);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                exchange.close();
            }
        });
        try {
            AcademicServiceUnavailableException exception = assertThrows(
                    AcademicServiceUnavailableException.class,
                    () -> adapter(slow, Duration.ofMillis(50)).requireExists(UUID.randomUUID()));
            assertTrue(exception.isTimeout());
        } finally {
            slow.stop(0);
        }
    }

    private static AcademicSubjectHttpAdapter adapter(HttpServer server, Duration readTimeout) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build());
        factory.setReadTimeout(readTimeout);
        RestClient client = RestClient.builder()
                .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
                .requestFactory(factory)
                .build();
        return new AcademicSubjectHttpAdapter(client, () -> "service-access-token");
    }

    private static HttpServer server(com.sun.net.httpserver.HttpHandler handler) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/subjects", handler);
        server.start();
        return server;
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status) throws java.io.IOException {
        exchange.sendResponseHeaders(status, -1);
        exchange.close();
    }
}
