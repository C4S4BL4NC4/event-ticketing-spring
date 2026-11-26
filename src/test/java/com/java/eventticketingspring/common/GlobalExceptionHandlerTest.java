package com.java.eventticketingspring.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void notFoundMapsTo404() throws Exception {
        mvc.perform(get("/t/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource not found"))
                .andExpect(jsonPath("$.detail").value("no such event"))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void conflictMapsTo409() throws Exception {
        mvc.perform(get("/t/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("seat already held"));
    }

    @Test
    void accessDeniedMapsTo403() throws Exception {
        mvc.perform(get("/t/denied")).andExpect(status().isForbidden());
    }

    @Test
    void validationErrorsListFieldsWith400() throws Exception {
        mvc.perform(post("/t/validate").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.name").value("must not be blank"));
    }

    @Test
    void malformedJsonMapsTo400() throws Exception {
        mvc.perform(post("/t/validate").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unexpectedErrorIs500WithoutLeakingDetails() throws Exception {
        mvc.perform(get("/t/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."));
    }

    record Body(@NotBlank String name) {}

    @RestController
    static class ThrowingController {
        @GetMapping("/t/not-found")
        void notFound() { throw new NotFoundException("no such event"); }

        @GetMapping("/t/conflict")
        void conflict() { throw new ConflictException("seat already held"); }

        @GetMapping("/t/denied")
        void denied() { throw new AccessDeniedException("nope"); }

        @GetMapping("/t/boom")
        void boom() { throw new IllegalStateException("secret internals"); }

        @PostMapping("/t/validate")
        void validate(@Valid @RequestBody Body body) {}
    }
}
