package com.bantting;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BanttingApplication {

    public static void main(String[] args) {
        SpringApplication.run(BanttingApplication.class, args);
    }
}
