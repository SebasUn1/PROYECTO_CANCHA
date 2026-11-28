package com.cancha.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.cancha.model.Cancha;

public interface CanchaRepository extends JpaRepository<Cancha, Long> {

    @EntityGraph(attributePaths = "sede")
    Optional<Cancha> findByIdAndActivaTrue(Long id);
}
