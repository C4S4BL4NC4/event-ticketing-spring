package com.java.eventticketingspring.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.java.eventticketingspring.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class OpenApiDocsTest extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;

    @Test
    void apiDocsArePublicAndDescribeTheApi() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Event Ticketing API"))
                .andExpect(jsonPath("$.paths['/api/v1/holds/{holdId}/pay'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventId}/holds'].post").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"));
    }

    @Test
    void swaggerUiIsReachableWithoutLogin() throws Exception {
        // /swagger-ui.html redirects to the bundled UI; it must not be blocked by security (401/403).
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
    }
}
