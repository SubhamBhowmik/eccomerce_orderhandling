package com.example.eccomerce_orderhandling;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(exclude = {UserDetailsServiceAutoConfiguration.class})
@EnableKafka
@EnableScheduling
public class EccomerceOrderhandlingApplication {

	public static void main(String[] args) {
		SpringApplication.run(EccomerceOrderhandlingApplication.class, args);
	}

}
