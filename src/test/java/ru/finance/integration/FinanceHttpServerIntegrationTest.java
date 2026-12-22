package ru.finance.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.finance.web.FinanceHttpServer;

class FinanceHttpServerIntegrationTest {

    private static FinanceHttpServer server;
    private static HttpClient client;
    private static String baseUrl;

    @BeforeAll
    static void setUp() throws IOException {
        server = new FinanceHttpServer(0);
        server.start();

        baseUrl = "http://127.0.0.1:" + server.getPort();

        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @AfterAll
    static void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void shouldReturnApplicationInformation() throws Exception {
        HttpResponse<String> response = sendGet("/");

        assertEquals(200, response.statusCode());

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();

        assertEquals("Personal Finance", json.get("application").getAsString());
        assertEquals("RUNNING", json.get("status").getAsString());
    }

    @Test
    void shouldReturnHealthyStatus() throws Exception {
        HttpResponse<String> response = sendGet("/health");

        assertEquals(200, response.statusCode());

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();

        assertEquals("UP", json.get("status").getAsString());
    }

    @Test
    void shouldReturnNotFoundForUnknownEndpoint() throws Exception {
        HttpResponse<String> response = sendGet("/unknown");

        assertEquals(404, response.statusCode());

        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();

        assertEquals("Not Found", json.get("error").getAsString());
    }

    @Test
    void shouldRejectPostRequestToHealthEndpoint() throws Exception {
        HttpRequest request =
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl + "/health"))
                        .timeout(Duration.ofSeconds(5))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(405, response.statusCode());
        assertEquals("GET", response.headers().firstValue("Allow").orElse(""));
    }

    @Test
    void shouldReturnJsonContentType() throws Exception {
        HttpResponse<String> response = sendGet("/health");

        String contentType = response.headers().firstValue("Content-Type").orElse("");

        assertTrue(contentType.startsWith("application/json"));
        assertTrue(contentType.contains("UTF-8"));
    }

    private HttpResponse<String> sendGet(String path) throws IOException, InterruptedException {

        HttpRequest request =
                HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl + path))
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();

        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
