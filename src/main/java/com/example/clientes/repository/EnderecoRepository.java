package com.example.clientes.repository;

import com.example.clientes.domain.Endereco;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EnderecoRepository extends JpaRepository<Endereco, Long> {

    Page<Endereco> findByClienteId(Long clienteId, Pageable pageable);

    Page<Endereco> findByClienteIdAndUf(Long clienteId, String uf, Pageable pageable);

    Optional<Endereco> findByIdAndClienteId(Long id, Long clienteId);

    long countByClienteId(Long clienteId);

    Optional<Endereco> findFirstByClienteIdOrderByIdDesc(Long clienteId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Endereco e SET e.principal = false WHERE e.clienteId = :clienteId AND e.principal = true")
    int desmarcarPrincipalPorClienteId(@Param("clienteId") Long clienteId);
}
