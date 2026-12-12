package com.librasphere;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class LibraSphereApplication {

    public static void main(String[] args) {
        SpringApplication.run(LibraSphereApplication.class, args);
    }
}
