package com.learninghub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** One deployable. Packages: user (accounts), learning (topics), security (tokens). */
@SpringBootApplication
@ConfigurationPropertiesScan
public class LearningHubApplication {
    public static void main(String[] args) {
        SpringApplication.run(LearningHubApplication.class, args);
    }
}
