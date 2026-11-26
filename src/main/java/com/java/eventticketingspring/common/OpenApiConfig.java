package com.java.eventticketingspring.common;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI metadata + a JWT "Authorize" button in Swagger UI. */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Event Ticketing API")
                        .version("v1")
                        .description("""
                                Event ticketing backend: organizers create events and seats, customers hold seats \
                                for 10 minutes and pay for them. Seats can never be double-booked, and payments \
                                are idempotent (send an `Idempotency-Key` header).

                                **Try it:** register a user via `/api/v1/auth/register`, copy the `accessToken`, \
                                click **Authorize** and paste it. Use payment token `tok_visa` to succeed or \
                                `tok_decline` to simulate a declined card."""))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
