package com.example.clientes.repository;

import com.example.clientes.domain.Cliente;
import com.example.clientes.dto.ClienteResumoResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    boolean existsByEmailIgnoreCase(String email);

    Page<Cliente> findByNomeContainingIgnoreCase(String nome, Pageable pageable);

    Optional<Cliente> findByEmailIgnoreCase(String email);

    Page<Cliente> findByEmailIgnoreCase(String email, Pageable pageable);

    Page<Cliente> findByAtivo(Boolean ativo, Pageable pageable);

    Page<Cliente> findByNomeContainingIgnoreCaseAndAtivo(String nome, Boolean ativo, Pageable pageable);

    Page<Cliente> findByEmailIgnoreCaseAndAtivo(String email, Boolean ativo, Pageable pageable);

    long countByAtivo(Boolean ativo);

    @Query("""
            SELECT new com.example.clientes.dto.ClienteResumoResponse(
                COUNT(c),
                COALESCE(SUM(CASE WHEN c.ativo = true THEN 1L ELSE 0L END), 0L),
                COALESCE(SUM(CASE WHEN c.ativo = false THEN 1L ELSE 0L END), 0L)
            )
            FROM Cliente c
            """)
    ClienteResumoResponse obterResumo();
}
