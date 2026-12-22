package com.subhash.ims.controller;

import com.subhash.ims.dto.UnitOption;
import com.subhash.ims.entity.Units;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/units")
public class UnitController {

    /** The enum never changes at runtime, so build the list once. */
    private static final List<UnitOption> UNITS =
            Arrays.stream(Units.values()).map(UnitOption::of).toList();

    @GetMapping
    public ResponseEntity<List<UnitOption>> getUnits() {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(UNITS);
    }
}
