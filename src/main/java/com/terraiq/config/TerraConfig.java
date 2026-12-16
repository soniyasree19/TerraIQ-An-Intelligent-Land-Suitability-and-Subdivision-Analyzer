package com.terraiq.config;

import com.terraiq.data.LandStore;
import com.terraiq.engine.TerraEngine;
import com.terraiq.engine.TerraSession;
import com.terraiq.report.ReportGenerator;
import com.terraiq.usage.ScoringConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.PropertySource;

import java.util.Properties;

/** Wires the pure-Java core into Spring. */
@Configuration
public class TerraConfig {

    /** Collects every property that starts with "score." so weights can be changed without recompiling. */
    @Bean
    public ScoringConfig scoringConfig(ConfigurableEnvironment env) {
        Properties props = new Properties();
        for (PropertySource<?> source : env.getPropertySources()) {
            if (source instanceof EnumerablePropertySource<?> eps) {
                for (String name : eps.getPropertyNames()) {
                    if (name.startsWith("score.")) {
                        props.setProperty(name, String.valueOf(env.getProperty(name)));
                    }
                }
            }
        }
        return new ScoringConfig(props);
    }

    @Bean
    public TerraEngine terraEngine(ScoringConfig config) {
        return new TerraEngine(config);
    }

    @Bean
    public TerraSession terraSession(LandStore store, TerraEngine engine,
                                     @Value("${terraiq.rain-mm:100}") double rainMm) {
        return new TerraSession(store, engine, rainMm);
    }

    @Bean
    public ReportGenerator reportGenerator(TerraEngine engine) {
        return new ReportGenerator(engine);
    }
}
