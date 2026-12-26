package com.alan.Analizer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AnalizerApplication {

	public static void main(String[] args) {
		SpringApplication.run(AnalizerApplication.class, args);
	}

}
