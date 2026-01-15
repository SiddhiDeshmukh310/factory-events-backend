package com.example.factory_events;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.example")
public class FactoryEventsApplication {

    public static void main(String[] args) {
        SpringApplication.run(FactoryEventsApplication.class, args);
    }
}
