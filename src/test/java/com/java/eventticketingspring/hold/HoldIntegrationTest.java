package com.java.eventticketingspring.hold;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.java.eventticketingspring.support.AbstractIntegrationTest;
import com.java.eventticketingspring.support.TestEvents;
import com.java.eventticketingspring.support.TestEvents.Created;
import com.java.eventticketingspring.support.TestUsers;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class HoldIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mvc;

    String organizer;
    String alice;
    String bob;
    Created event;

    @BeforeEach
    void setUp() throws Exception {
        organizer = TestUsers.bearer(mvc, "ORGANIZER");
        alice = TestUsers.bearer(mvc, "CUSTOMER");
        bob = TestUsers.bearer(mvc, "CUSTOMER");
        event = TestEvents.eventWithSeats(mvc, organizer, 3);
    }

    private org.springframework.test.web.servlet.ResultActions hold(String bearer, long seatId) throws Exception {
        return mvc.perform(post("/api/v1/events/{id}/holds", event.eventId()).header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON).content("{\"seatId\":%d}".formatted(seatId)));
    }

    @Test
    void customerHoldsSeatAndItBecomesHeld() throws Exception {
        hold(alice, event.firstSeatId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.expiresAt").exists());

        mvc.perform(get("/api/v1/events/{id}/seats", event.eventId()).param("status", "HELD").header("Authorization", alice))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void secondCustomerCannotHoldAnAlreadyHeldSeat() throws Exception {
        hold(alice, event.firstSeatId()).andExpect(status().isCreated());
        hold(bob, event.firstSeatId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"));
    }

    @Test
    void organizerCannotHold() throws Exception {
        hold(organizer, event.firstSeatId()).andExpect(status().isForbidden());
    }

    @Test
    void unknownSeatIs404() throws Exception {
        hold(alice, 99999999L).andExpect(status().isNotFound());
    }

    @Test
    void seatFromAnotherEventIs404() throws Exception {
        Created other = TestEvents.eventWithSeats(mvc, organizer, 1);
        hold(alice, other.firstSeatId()).andExpect(status().isNotFound());
    }

    @Test
    void releasingAHoldFreesTheSeatForSomeoneElse() throws Exception {
        String body = hold(alice, event.firstSeatId()).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long holdId = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(delete("/api/v1/holds/{id}", holdId).header("Authorization", alice))
                .andExpect(status().isNoContent());

        hold(bob, event.firstSeatId()).andExpect(status().isCreated());
    }

    @Test
    void cannotReleaseSomeoneElsesHold() throws Exception {
        String body = hold(alice, event.firstSeatId()).andReturn().getResponse().getContentAsString();
        long holdId = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(delete("/api/v1/holds/{id}", holdId).header("Authorization", bob))
                .andExpect(status().isForbidden());
    }

    @Test
    void releasingTwiceIsConflict() throws Exception {
        String body = hold(alice, event.firstSeatId()).andReturn().getResponse().getContentAsString();
        long holdId = ((Number) JsonPath.read(body, "$.id")).longValue();
        mvc.perform(delete("/api/v1/holds/{id}", holdId).header("Authorization", alice)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/holds/{id}", holdId).header("Authorization", alice)).andExpect(status().isConflict());
    }
}
