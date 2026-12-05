package com.leaklens;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class LeakLensApplication {

    public static void main(String[] args) {
        SpringApplication.run(LeakLensApplication.class, args);
    }
}
