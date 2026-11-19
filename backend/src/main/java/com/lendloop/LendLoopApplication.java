package com.lendloop;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** LendLoop backend: REST API for the campus marketplace. Borrow. Return. Repeat. */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class LendLoopApplication {

    public static void main(String[] args) {
        // Hibernate generates proxies with Byte Buddy; this lets it run on JDKs newer than
        // the Java 21 the project targets. It has no effect on Java 21 itself.
        System.setProperty("net.bytebuddy.experimental", "true");
        SpringApplication.run(LendLoopApplication.class, args);
    }
}
