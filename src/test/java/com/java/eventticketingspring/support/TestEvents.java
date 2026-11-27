package com.java.eventticketingspring.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Test helper: creates an event with seats through the real API. */
public final class TestEvents {

    private TestEvents() {}

    public record Created(long eventId, long firstSeatId) {}

    public static Created eventWithSeats(MockMvc mvc, String organizerBearer, int seatCount) throws Exception {
        String event = mvc.perform(post("/api/v1/events").header("Authorization", organizerBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Test Event\",\"venue\":\"Arena\",\"startsAt\":\"%s\"}"
                                .formatted(Instant.now().plus(30, ChronoUnit.DAYS))))
                .andReturn().getResponse().getContentAsString();
        long eventId = Json.longAt(event, "$.id");

        String seats = mvc.perform(post("/api/v1/events/{id}/seats", eventId).header("Authorization", organizerBearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prefix\":\"S\",\"count\":%d,\"price\":10.00}".formatted(seatCount)))
                .andReturn().getResponse().getContentAsString();
        long firstSeatId = Json.longAt(seats, "$[0].id");
        return new Created(eventId, firstSeatId);
    }
}
