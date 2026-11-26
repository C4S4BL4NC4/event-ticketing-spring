package com.java.eventticketingspring.event;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.java.eventticketingspring.support.AbstractIntegrationTest;
import com.java.eventticketingspring.support.TestUsers;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class EventIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mvc;

    String organizer;
    String otherOrganizer;
    String customer;

    @BeforeEach
    void users() throws Exception {
        organizer = TestUsers.bearer(mvc, "ORGANIZER");
        otherOrganizer = TestUsers.bearer(mvc, "ORGANIZER");
        customer = TestUsers.bearer(mvc, "CUSTOMER");
    }

    private String eventJson(String name, Instant startsAt) {
        return "{\"name\":\"%s\",\"venue\":\"Arena\",\"startsAt\":\"%s\"}".formatted(name, startsAt);
    }

    private long createEvent(String auth, String name) throws Exception {
        String body = mvc.perform(post("/api/v1/events").header("Authorization", auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson(name, Instant.now().plus(30, ChronoUnit.DAYS))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String seatsJson(String prefix, int count) {
        return "{\"prefix\":\"%s\",\"count\":%d,\"price\":25.50}".formatted(prefix, count);
    }

    @Test
    void customerCannotCreateEvent() throws Exception {
        mvc.perform(post("/api/v1/events").header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson("Nope", Instant.now().plus(1, ChronoUnit.DAYS))))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedCannotListEvents() throws Exception {
        mvc.perform(get("/api/v1/events")).andExpect(status().isUnauthorized());
    }

    @Test
    void organizerCreatesEventAndOwnsIt() throws Exception {
        mvc.perform(post("/api/v1/events").header("Authorization", organizer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson("Rock Night", Instant.now().plus(10, ChronoUnit.DAYS))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Rock Night"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void pastStartDateIsRejected() throws Exception {
        mvc.perform(post("/api/v1/events").header("Authorization", organizer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson("Old", Instant.now().minus(1, ChronoUnit.DAYS))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.startsAt").exists());
    }

    @Test
    void organizerCannotAddSeatsToSomeoneElsesEvent() throws Exception {
        long eventId = createEvent(organizer, "Mine");
        mvc.perform(post("/api/v1/events/{id}/seats", eventId).header("Authorization", otherOrganizer)
                        .contentType(MediaType.APPLICATION_JSON).content(seatsJson("A", 5)))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotAddSeats() throws Exception {
        long eventId = createEvent(organizer, "Mine");
        mvc.perform(post("/api/v1/events/{id}/seats", eventId).header("Authorization", customer)
                        .contentType(MediaType.APPLICATION_JSON).content(seatsJson("A", 5)))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerAddsSeatsAndTheyArePaginated() throws Exception {
        long eventId = createEvent(organizer, "Seated");
        mvc.perform(post("/api/v1/events/{id}/seats", eventId).header("Authorization", organizer)
                        .contentType(MediaType.APPLICATION_JSON).content(seatsJson("A", 5)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0].label").value("A1"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));

        mvc.perform(get("/api/v1/events/{id}/seats", eventId).param("size", "2").header("Authorization", customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        mvc.perform(get("/api/v1/events/{id}/seats", eventId).param("status", "BOOKED").header("Authorization", customer))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void duplicateSeatLabelsAreConflict() throws Exception {
        long eventId = createEvent(organizer, "Dupes");
        String add = seatsJson("B", 3);
        mvc.perform(post("/api/v1/events/{id}/seats", eventId).header("Authorization", organizer)
                .contentType(MediaType.APPLICATION_JSON).content(add)).andExpect(status().isCreated());
        mvc.perform(post("/api/v1/events/{id}/seats", eventId).header("Authorization", organizer)
                        .contentType(MediaType.APPLICATION_JSON).content(add))
                .andExpect(status().isConflict());
    }

    @Test
    void eventSearchFiltersByNameAndPaginates() throws Exception {
        String tag = "Fest" + UUID.randomUUID().toString().substring(0, 8);
        createEvent(organizer, tag + " One");
        createEvent(organizer, tag + " Two");
        createEvent(organizer, "Unrelated " + UUID.randomUUID());

        mvc.perform(get("/api/v1/events").param("q", tag.toLowerCase()).param("size", "1").header("Authorization", customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void unknownEventIs404AndBadSortIs400() throws Exception {
        mvc.perform(get("/api/v1/events/{id}", 999999).header("Authorization", customer))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/events").param("sort", "nonsense").header("Authorization", customer))
                .andExpect(status().isBadRequest());
    }
}
