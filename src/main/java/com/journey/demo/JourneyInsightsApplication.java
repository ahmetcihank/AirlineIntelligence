package com.journey.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

// JPA wiring (@EntityScan / @EnableJpaRepositories) lives in JpaPersistenceConfiguration so that it
// only activates under the "postgres" profile; the default "inmemory" profile needs no datasource.
@SpringBootApplication(scanBasePackages = "com.journey")
@EnableAsync
public class JourneyInsightsApplication {

	public static void main(String[] args) {
		SpringApplication.run(JourneyInsightsApplication.class, args);
	}

}
