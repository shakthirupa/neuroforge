package com.neuroforge.nexus.config;

import com.neuroforge.nexus.service.SlotService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the BLUE and GREEN release slots on first start. No demo data is inserted. */
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.jobs.ops",havingValue="true",matchIfMissing=true)
public class OpsSeeder implements ApplicationRunner {

    private final SlotService slots;

    public OpsSeeder(SlotService slots) {
        this.slots = slots;
    }

    @Override
    public void run(ApplicationArguments args) {
        slots.ensureSeeded();
    }
}
