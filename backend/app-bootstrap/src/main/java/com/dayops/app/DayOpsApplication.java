package com.dayops.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

/** Composition root: scans every module on the classpath and wires them together. */
@SpringBootApplication(scanBasePackages = "com.dayops")
public class DayOpsApplication {

    public static void main(String[] args) {
        SpringApplication.run(DayOpsApplication.class, args);
    }

    /** One clock for the whole app so tests can pin time. */
    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
