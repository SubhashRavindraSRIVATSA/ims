package com.subhash.ims.controller;

import com.subhash.ims.entity.Supermarket;
import com.subhash.ims.repository.SupermarketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/supermarkets")
@RequiredArgsConstructor
public class SupermarketController {

    private final SupermarketRepository supermarketRepository;

    @GetMapping
    public List<Supermarket> getSupermarkets() {
        return supermarketRepository.findAllByOrderByNameAsc();
    }
}
