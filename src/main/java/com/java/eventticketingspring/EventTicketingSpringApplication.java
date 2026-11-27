package com.java.eventticketingspring;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class EventTicketingSpringApplication {

    public static void main(String[] args) {
        SpringApplication.run(EventTicketingSpringApplication.class, args);
    }

}
