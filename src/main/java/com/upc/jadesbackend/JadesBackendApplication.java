package com.upc.jadesbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class JadesBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(JadesBackendApplication.class, args);
    }

}
