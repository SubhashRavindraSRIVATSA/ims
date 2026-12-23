package com.subhash.ims.config;

import com.subhash.ims.entity.Supermarket;
import com.subhash.ims.repository.SupermarketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/** Makes sure the supermarket drop-down is never empty: adds any missing chains at startup. */
@Component
@RequiredArgsConstructor
@Slf4j
public class SupermarketSeeder implements ApplicationRunner {

    public static final List<String> FRENCH_SUPERMARKETS = List.of(
            "Action", "Aldi", "Auchan", "Biocoop", "Carrefour", "Casino", "Cora", "Franprix",
            "Grand Frais", "IKEA", "Intermarché", "Leclerc", "Lidl", "Match", "Monoprix", "Naturalia",
            "Netto", "Picard", "Stokomani", "Super U");

    private final SupermarketRepository repository;

    @Override
    public void run(ApplicationArguments args) {
        int added = 0;
        for (String name : FRENCH_SUPERMARKETS) {
            if (!repository.existsByNameIgnoreCase(name)) {
                repository.save(new Supermarket(null, name));
                added++;
            }
        }
        if (added > 0) log.info("Seeded {} supermarkets", added);
    }
}
