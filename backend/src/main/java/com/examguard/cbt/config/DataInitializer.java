package com.examguard.cbt.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Demo users and seed data have been removed.
 * The database schema is managed by spring.jpa.hibernate.ddl-auto=update.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(DataInitializer.class);

    @Override
    public void run(String... args) {
        logger.info("ExamGuard CBT started — no demo data seeded.");
    }
}
