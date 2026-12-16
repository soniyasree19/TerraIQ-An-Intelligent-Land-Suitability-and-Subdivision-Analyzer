package com.terraiq.config;

import com.terraiq.engine.TerraSession;
import com.terraiq.report.ConsoleMenu;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Runs the console menu after Spring Boot has set up the database. */
@Component
@Order(2)
public class ConsoleRunner implements CommandLineRunner {

    private final TerraSession session;

    public ConsoleRunner(TerraSession session) {
        this.session = session;
    }

    @Override
    public void run(String... args) {
        new ConsoleMenu(session, new BufferedReader(new InputStreamReader(System.in)), System.out).run();
    }
}
