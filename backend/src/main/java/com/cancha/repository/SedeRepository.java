package com.cancha.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.cancha.model.Sede;

public interface SedeRepository extends JpaRepository<Sede, Long> {

    // Trae las canchas en la misma consulta: son pocas y siempre se muestran juntas.
    @EntityGraph(attributePaths = "canchas")
    List<Sede> findByActivaTrueOrderByIdAsc();

    @EntityGraph(attributePaths = "canchas")
    Optional<Sede> findBySlugAndActivaTrue(String slug);
}
