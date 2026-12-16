package com.pentefino;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PenteFinoApplication {

    public static void main(String[] args) {
        SpringApplication.run(PenteFinoApplication.class, args);
    }
}
