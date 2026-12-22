package edu.sst.homerepairservicehub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class Lab02ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CustomerProfileRepository customerProfileRepository;

    @Autowired
    private RepairRequestRepository repairRequestRepository;

    @BeforeEach
    void cleanDatabase() {
        repairRequestRepository.deleteAll();
        customerProfileRepository.deleteAll();
    }

    @Test
    void sampleWalkthroughAndFullCrudWork() throws Exception {
        long samId = createProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                "[\"north-district\"]"
        );

        long tapId = createListing(
                "Leaking kitchen tap",
                "Kitchen tap leaks at the base",
                "[\"plumbing\"]",
                samId
        );

        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(samId))
                .andExpect(jsonPath("$[0].name").value("Sam Patel"))
                .andExpect(jsonPath("$[0].email").value("sam@example.test"))
                .andExpect(jsonPath("$[0].description").value("Customer in North District"))
                .andExpect(jsonPath("$[0].tags", contains("north-district")));

        mockMvc.perform(get("/api/profiles/{id}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(samId))
                .andExpect(jsonPath("$.name").value("Sam Patel"));

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(tapId))
                .andExpect(jsonPath("$[0].title").value("Leaking kitchen tap"))
                .andExpect(jsonPath("$[0].description").value("Kitchen tap leaks at the base"))
                .andExpect(jsonPath("$[0].tags", contains("plumbing")))
                .andExpect(jsonPath("$[0].ownerId").value(samId));

        mockMvc.perform(get("/api/listings/{id}", tapId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(tapId))
                .andExpect(jsonPath("$.ownerId").value(samId));

        // Mixed-case exact tag search returns each record once
        mockMvc.perform(get("/api/profiles/search").param("tag", "North-District"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(samId));

        mockMvc.perform(get("/api/listings/search").param("tag", "PLUMBING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(tapId));

        // Partial tag must NOT match
        mockMvc.perform(get("/api/listings/search").param("tag", "plumb"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Lookup listing through its owner
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(tapId));
    }

    @Test
    void profilePutReplacesFullStateAndPatchPreservesOmittedAndExplicitNullFields() throws Exception {
        long samId = createProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                "[\"north-district\"]"
        );

        // PUT with full editable state (same email in different case should succeed)
        mockMvc.perform(put("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sam R. Patel",
                                  "email": "SAM@example.test",
                                  "description": "Homeowner in North & Central District",
                                  "tags": ["north-district", "central-district", "North-District"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(samId))
                .andExpect(jsonPath("$.name").value("Sam R. Patel"))
                .andExpect(jsonPath("$.email").value("SAM@example.test"))
                .andExpect(jsonPath("$.description").value("Homeowner in North & Central District"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("north-district", "central-district")))
                .andExpect(jsonPath("$.tags", hasSize(2)));

        // PATCH changing only description with explicit nulls on other fields preserves them
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": null,
                                  "email": null,
                                  "description": "Updated North District note",
                                  "tags": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(samId))
                .andExpect(jsonPath("$.name").value("Sam R. Patel"))
                .andExpect(jsonPath("$.email").value("SAM@example.test"))
                .andExpect(jsonPath("$.description").value("Updated North District note"))
                .andExpect(jsonPath("$.tags", hasSize(2)));

        // PUT missing tags must fail with 400
        mockMvc.perform(put("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sam Patel",
                                  "email": "sam@example.test",
                                  "description": "Customer in North District"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listingPutAndPatchPreserveIdAndValidateOwner() throws Exception {
        long samId = createProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                "[\"north-district\"]"
        );
        long mayaId = createProfile(
                "Maya Lin",
                "maya@example.test",
                "Customer in South District",
                "[\"south-district\"]"
        );

        long listingId = createListing(
                "Leaking kitchen tap",
                "Kitchen tap leaks at the base",
                "[\"plumbing\", \"urgent\"]",
                samId
        );

        // PATCH title only (ownerId omitted, description explicit null)
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Leaking kitchen sink tap",
                                  "description": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.title").value("Leaking kitchen sink tap"))
                .andExpect(jsonPath("$.description").value("Kitchen tap leaks at the base"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("plumbing", "urgent")))
                .andExpect(jsonPath("$.ownerId").value(samId));

        // PUT replaces full state and reassigns owner
        mockMvc.perform(put("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Bathroom pipe leak",
                                  "description": "Pipe drips under bathroom basin",
                                  "tags": ["plumbing", "bathroom"],
                                  "ownerId": %d
                                }
                                """.formatted(mayaId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.title").value("Bathroom pipe leak"))
                .andExpect(jsonPath("$.ownerId").value(mayaId));

        // Existing owner with no listings returns 200 empty array
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Reassigned owner now has the listing
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", mayaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(listingId));

        // PATCH with unknown owner returns 404
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerId": 9999
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void errorStatusesForValidationNotFoundAndConflict() throws Exception {
        long samId = createProfile(
                "Sam Patel",
                "sam@example.test",
                "Customer in North District",
                "[\"north-district\"]"
        );
        createProfile(
                "Maya Lin",
                "maya@example.test",
                "Customer in South District",
                "[\"south-district\"]"
        );

        // 409 duplicate email (case-insensitive) on POST
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Another Sam",
                                  "email": "SAM@EXAMPLE.TEST",
                                  "description": "Duplicate email check",
                                  "tags": ["west-district"]
                                }
                                """))
                .andExpect(status().isConflict());

        // 409 duplicate email on PATCH
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "MAYA@example.test"
                                }
                                """))
                .andExpect(status().isConflict());

        // 400 invalid email & blank tag search & blank tag element
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bad User",
                                  "email": "not-an-email",
                                  "description": "Invalid email test",
                                  "tags": ["north-district"]
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/listings/search").param("tag", ""))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "   "
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Bad tag",
                                  "description": "Contains blank tag",
                                  "tags": ["plumbing", " "],
                                  "ownerId": %d
                                }
                                """.formatted(samId)))
                .andExpect(status().isBadRequest());

        // 404 missing records and unknown owner
        mockMvc.perform(get("/api/profiles/9999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/listings/9999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/listings/by-owner/9999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Orphan listing",
                                  "description": "Owner does not exist",
                                  "tags": ["electrical"],
                                  "ownerId": 9999
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    private long createProfile(String name, String email, String description, String tagsJson) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "email": "%s",
                                  "description": "%s",
                                  "tags": %s
                                }
                                """.formatted(name, email, description, tagsJson)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }

    private long createListing(String title, String description, String tagsJson, long ownerId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s",
                                  "description": "%s",
                                  "tags": %s,
                                  "ownerId": %d
                                }
                                """.formatted(title, description, tagsJson, ownerId)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("id").asLong();
    }
}
