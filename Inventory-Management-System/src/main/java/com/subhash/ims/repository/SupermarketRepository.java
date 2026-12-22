package com.subhash.ims.repository;

import com.subhash.ims.entity.Supermarket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupermarketRepository extends JpaRepository<Supermarket, Long> {
    List<Supermarket> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
