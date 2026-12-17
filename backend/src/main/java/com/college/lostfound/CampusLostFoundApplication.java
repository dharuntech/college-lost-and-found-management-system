package com.college.lostfound;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(
        exclude =
                org.springframework.boot.autoconfigure.security.servlet
                        .UserDetailsServiceAutoConfiguration.class)
public class CampusLostFoundApplication {

    public static void main(String[] args) {
        java.util.TimeZone.setDefault(
                java.util.TimeZone.getTimeZone(
                        java.time.ZoneId.of(
                                System.getenv().getOrDefault("CAMPUS_TIME_ZONE", "UTC"))));
        SpringApplication.run(CampusLostFoundApplication.class, args);
    }
}
