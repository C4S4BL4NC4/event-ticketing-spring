package com.java.eventticketingspring.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Test helper: registers a fresh user through the real API and returns a "Bearer ..." header value. */
public final class TestUsers {

    private TestUsers() {}

    /** {@code count} distinct registered customers, as "Bearer ..." header values. */
    public static java.util.List<String> customers(MockMvc mvc, int count) throws Exception {
        java.util.List<String> bearers = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            bearers.add(bearer(mvc, "CUSTOMER"));
        }
        return bearers;
    }

    public static String bearer(MockMvc mvc, String role) throws Exception {
        String body = "{\"email\":\"%s@example.com\",\"password\":\"password123\",\"role\":\"%s\"}"
                .formatted(UUID.randomUUID(), role);
        String response = mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(response, "$.accessToken");
    }
}
