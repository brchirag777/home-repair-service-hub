package edu.sst.homerepairservicehub;

import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class HomeRepairServiceHubApiIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private CustomerProfileRepository customerProfileRepository;

    @Autowired
    private RepairRequestRepository repairRequestRepository;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        repairRequestRepository.deleteAll();
        customerProfileRepository.deleteAll();
    }

    @Test
    void sampleWalkthroughAndTagLookupFlow() throws Exception {
        // 1. Create Sam Patel (sam@example.test)
        String samPayload = """
                {
                  "name": "Sam Patel",
                  "email": "sam@example.test",
                  "description": "Customer in North District",
                  "tags": ["north-district", "residential"]
                }
                """;

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(samPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name", is("Sam Patel")))
                .andExpect(jsonPath("$.email", is("sam@example.test")))
                .andExpect(jsonPath("$.description", is("Customer in North District")))
                .andExpect(jsonPath("$.tags", contains("north-district", "residential")))
                .andExpect(jsonPath("$.createdAt", notNullValue()))
                .andExpect(jsonPath("$.updatedAt", notNullValue()))
                .andExpect(jsonPath("$.repairRequests").doesNotExist());

        Long samId = customerProfileRepository.findByEmailIgnoreCase("sam@example.test")
                .orElseThrow()
                .getId();

        // 2. Create Leaking kitchen tap under Sam Patel's profile
        String tapListingPayload = """
                {
                  "title": "Leaking kitchen tap",
                  "description": "Kitchen tap leaks at the base",
                  "tags": ["plumbing", "kitchen"],
                  "ownerId": %d
                }
                """.formatted(samId);

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tapListingPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title", is("Leaking kitchen tap")))
                .andExpect(jsonPath("$.description", is("Kitchen tap leaks at the base")))
                .andExpect(jsonPath("$.tags", contains("plumbing", "kitchen")))
                .andExpect(jsonPath("$.ownerId", is(samId.intValue())))
                .andExpect(jsonPath("$.ownerName", is("Sam Patel")))
                .andExpect(jsonPath("$.owner").doesNotExist());

        // 3. Find each record by tag (including mixed-case) and verify complete-tag matching
        mockMvc.perform(get("/api/profiles/search").param("tag", "north-district"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].email", is("sam@example.test")));

        mockMvc.perform(get("/api/profiles/search").param("tag", "NORTH-DISTRICT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id", is(samId.intValue())));

        // Partial tag must NOT match ("Match a complete tag without regard to case")
        mockMvc.perform(get("/api/profiles/search").param("tag", "north"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search").param("tag", "plumbing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Leaking kitchen tap")));

        mockMvc.perform(get("/api/listings/search").param("tag", "PlUmBiNg"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Leaking kitchen tap")));

        mockMvc.perform(get("/api/listings/search").param("tag", "plumb"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 4. Retrieve listing through its owner
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title", is("Leaking kitchen tap")))
                .andExpect(jsonPath("$[0].ownerId", is(samId.intValue())));
    }

    @Test
    void customerProfileCrudPutPatchExplicitNullAndErrorHandling() throws Exception {
        String createFirst = """
                {
                  "name": "Sam Patel",
                  "email": "sam@example.test",
                  "description": "Customer in North District",
                  "tags": ["north-district"]
                }
                """;

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createFirst))
                .andExpect(status().isCreated());

        Long samId = customerProfileRepository.findByEmailIgnoreCase("sam@example.test")
                .orElseThrow()
                .getId();

        // Duplicate email (case-insensitive) -> 409 Conflict
        String duplicateEmail = """
                {
                  "name": "Another Sam",
                  "email": "SAM@EXAMPLE.TEST",
                  "description": "Duplicate email check",
                  "tags": ["south-district"]
                }
                """;

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicateEmail))
                .andExpect(status().isConflict());

        // Create second profile for cross-profile conflict checks
        String createSecond = """
                {
                  "name": "Priya Nair",
                  "email": "priya@example.test",
                  "description": "Customer in East District",
                  "tags": ["east-district"]
                }
                """;

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createSecond))
                .andExpect(status().isCreated());

        // List all & retrieve by ID
        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/profiles/{id}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Sam Patel")));

        // PUT full replace preserves generated ID and replaces full editable state
        String replacePayload = """
                {
                  "name": "Sam R. Patel",
                  "email": "sam.patel@example.test",
                  "description": "Customer in Central District",
                  "tags": ["central-district", "apartment"]
                }
                """;

        mockMvc.perform(put("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replacePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(samId.intValue())))
                .andExpect(jsonPath("$.name", is("Sam R. Patel")))
                .andExpect(jsonPath("$.email", is("sam.patel@example.test")))
                .andExpect(jsonPath("$.description", is("Customer in Central District")))
                .andExpect(jsonPath("$.tags", contains("central-district", "apartment")));

        // PATCH one field preserves the rest; explicit null also leaves fields unchanged
        String patchPayload = """
                {
                  "description": "Customer in Central & North District",
                  "name": null,
                  "tags": null
                }
                """;

        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(samId.intValue())))
                .andExpect(jsonPath("$.name", is("Sam R. Patel")))
                .andExpect(jsonPath("$.email", is("sam.patel@example.test")))
                .andExpect(jsonPath("$.description", is("Customer in Central & North District")))
                .andExpect(jsonPath("$.tags", contains("central-district", "apartment")));

        // PATCH email to another existing customer's email -> 409 Conflict
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"priya@example.test\"}"))
                .andExpect(status().isConflict());

        // Missing profile -> 404 Not Found
        mockMvc.perform(get("/api/profiles/99999"))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(replacePayload))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/profiles/99999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Ghost\"}"))
                .andExpect(status().isNotFound());

        // Invalid inputs -> 400 Bad Request
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\", \"email\": \"not-an-email\", \"description\": \"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"   \"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void repairRequestCrudPutPatchOwnerChecksAndErrorHandling() throws Exception {
        // Create two owners
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sam Patel",
                                  "email": "sam@example.test",
                                  "description": "Customer in North District",
                                  "tags": ["north-district"]
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Maya Rao",
                                  "email": "maya@example.test",
                                  "description": "Customer in West District",
                                  "tags": ["west-district"]
                                }
                                """))
                .andExpect(status().isCreated());

        Long samId = customerProfileRepository.findByEmailIgnoreCase("sam@example.test").orElseThrow().getId();
        Long mayaId = customerProfileRepository.findByEmailIgnoreCase("maya@example.test").orElseThrow().getId();

        // Existing owner with zero listings returns 200 []
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", mayaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Unknown owner lookup returns 404
        mockMvc.perform(get("/api/listings/by-owner/99999"))
                .andExpect(status().isNotFound());

        // Creating listing for unknown owner returns 404
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Broken doorbell",
                                  "description": "Chime does not ring",
                                  "tags": ["electrical"],
                                  "ownerId": 99999
                                }
                                """))
                .andExpect(status().isNotFound());

        // Create valid listing
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Leaking kitchen tap",
                                  "description": "Kitchen tap leaks at the base",
                                  "tags": ["plumbing"],
                                  "ownerId": %d
                                }
                                """.formatted(samId)))
                .andExpect(status().isCreated());

        Long listingId = repairRequestRepository.findAll().get(0).getId();

        // List all & retrieve by ID
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/api/listings/{id}", listingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title", is("Leaking kitchen tap")));

        // PUT full replace (including reassigning to another valid owner)
        String putListing = """
                {
                  "title": "Kitchen mixer tap replacement",
                  "description": "Replace worn cartridge and base seal",
                  "tags": ["plumbing", "fixture"],
                  "ownerId": %d
                }
                """.formatted(mayaId);

        mockMvc.perform(put("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putListing))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(listingId.intValue())))
                .andExpect(jsonPath("$.title", is("Kitchen mixer tap replacement")))
                .andExpect(jsonPath("$.ownerId", is(mayaId.intValue())))
                .andExpect(jsonPath("$.ownerName", is("Maya Rao")))
                .andExpect(jsonPath("$.tags", contains("plumbing", "fixture")));

        // PATCH single field + explicit null preserves untouched fields
        String patchListing = """
                {
                  "description": "Replace cartridge, base seal, and supply hose",
                  "title": null,
                  "tags": null,
                  "ownerId": null
                }
                """;

        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchListing))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(listingId.intValue())))
                .andExpect(jsonPath("$.title", is("Kitchen mixer tap replacement")))
                .andExpect(jsonPath("$.description", is("Replace cartridge, base seal, and supply hose")))
                .andExpect(jsonPath("$.ownerId", is(mayaId.intValue())))
                .andExpect(jsonPath("$.tags", contains("plumbing", "fixture")));

        // Missing listing -> 404; invalid inputs -> 400
        mockMvc.perform(get("/api/listings/99999"))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerId\": 99999}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"\", \"description\": \"\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/listings/search").param("tag", ""))
                .andExpect(status().isBadRequest());
    }
}
