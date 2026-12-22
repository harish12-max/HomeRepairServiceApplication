package edu.sst.homerepairservicehub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PersistenceAcrossRestartTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void recordsSurviveApplicationRestartOnFileBackedH2(@TempDir Path tempDir) throws Exception {
        String dbFile = tempDir.resolve("homerepairdb").toAbsolutePath().toString().replace("\\", "/");
        String jdbcUrl = "jdbc:h2:file:" + dbFile;

        long profileId;
        long listingId;

        // First boot: create Sam Patel and Leaking kitchen tap via real HTTP endpoints
        try (ConfigurableApplicationContext firstContext = SpringApplication.run(
                HomeRepairServiceHubApplication.class,
                "--server.port=0",
                "--spring.datasource.url=" + jdbcUrl,
                "--spring.h2.console.enabled=false"
        )) {
            int port = firstContext.getEnvironment().getProperty("local.server.port", Integer.class);
            String baseUrl = "http://localhost:" + port;

            HttpResponse<String> createProfile = postJson(baseUrl + "/api/profiles", """
                    {
                      "name": "Sam Patel",
                      "email": "sam@example.test",
                      "description": "Customer in North District",
                      "tags": ["north-district"]
                    }
                    """);
            assertEquals(201, createProfile.statusCode());
            profileId = objectMapper.readTree(createProfile.body()).get("id").asLong();

            HttpResponse<String> createListing = postJson(baseUrl + "/api/listings", """
                    {
                      "title": "Leaking kitchen tap",
                      "description": "Kitchen tap leaks at the base",
                      "tags": ["plumbing"],
                      "ownerId": %d
                    }
                    """.formatted(profileId));
            assertEquals(201, createListing.statusCode());
            listingId = objectMapper.readTree(createListing.body()).get("id").asLong();
        }

        // Second boot: fresh Spring context + fresh connection pool on the same H2 file
        try (ConfigurableApplicationContext secondContext = SpringApplication.run(
                HomeRepairServiceHubApplication.class,
                "--server.port=0",
                "--spring.datasource.url=" + jdbcUrl,
                "--spring.h2.console.enabled=false"
        )) {
            int port = secondContext.getEnvironment().getProperty("local.server.port", Integer.class);
            String baseUrl = "http://localhost:" + port;

            HttpResponse<String> profileResponse = get(baseUrl + "/api/profiles/" + profileId);
            assertEquals(200, profileResponse.statusCode());
            JsonNode profile = objectMapper.readTree(profileResponse.body());
            assertEquals("Sam Patel", profile.get("name").asText());
            assertEquals("sam@example.test", profile.get("email").asText());
            assertEquals("Customer in North District", profile.get("description").asText());
            assertEquals("north-district", profile.get("tags").get(0).asText());

            HttpResponse<String> listingResponse = get(baseUrl + "/api/listings/" + listingId);
            assertEquals(200, listingResponse.statusCode());
            JsonNode listing = objectMapper.readTree(listingResponse.body());
            assertEquals("Leaking kitchen tap", listing.get("title").asText());
            assertEquals("Kitchen tap leaks at the base", listing.get("description").asText());
            assertEquals("plumbing", listing.get("tags").get(0).asText());
            assertEquals(profileId, listing.get("ownerId").asLong());

            HttpResponse<String> ownerListingsResponse = get(baseUrl + "/api/listings/by-owner/" + profileId);
            assertEquals(200, ownerListingsResponse.statusCode());
            JsonNode ownerListings = objectMapper.readTree(ownerListingsResponse.body());
            assertEquals(1, ownerListings.size());
            assertEquals(listingId, ownerListings.get(0).get("id").asLong());
        }
    }

    private HttpResponse<String> postJson(String url, String json) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
