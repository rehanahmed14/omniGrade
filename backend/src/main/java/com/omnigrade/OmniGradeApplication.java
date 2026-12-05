package com.omnigrade;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class OmniGradeApplication {

    public static void main(String[] args) {
        SpringApplication.run(OmniGradeApplication.class, args);
    }
}
