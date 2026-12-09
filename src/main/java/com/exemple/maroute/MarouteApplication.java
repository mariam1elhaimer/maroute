package com.exemple.maroute;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MarouteApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarouteApplication.class, args);
    }
}