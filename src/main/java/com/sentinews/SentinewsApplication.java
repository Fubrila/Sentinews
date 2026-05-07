package com.sentinews;

import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.sentinews")
@EntityScan(basePackages = "com.sentinews.entity")
@EnableJpaRepositories(basePackages = "com.sentinews.repository")
@EnableScheduling
public class SentinewsApplication {
    public static void main(String[] args) {
        SpringApplication.run(SentinewsApplication.class, args);
    }
}
