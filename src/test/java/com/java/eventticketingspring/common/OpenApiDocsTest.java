package com.java.eventticketingspring.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.java.eventticketingspring.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

class OpenApiDocsTest extends AbstractIntegrationTest {

    @Test
    void apiDocsArePublicAndDescribeTheApi() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Event Ticketing API"))
                .andExpect(jsonPath("$.paths['/api/v1/holds/{holdId}/pay'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventId}/holds'].post").exists())
                // @CurrentUserId is injected from the JWT, so it must not appear as an API parameter.
                .andExpect(jsonPath("$.paths['/api/v1/holds/{holdId}/pay'].post.parameters[*].name")
                        .value(org.hamcrest.Matchers.containsInAnyOrder("holdId", "Idempotency-Key")))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void swaggerUiIsReachableWithoutLogin() throws Exception {
        // /swagger-ui.html redirects to the bundled UI; it must not be blocked by security (401/403).
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    }
}
