package com.example.clientes.controller;

import com.example.clientes.dto.EnderecoRequest;
import com.example.clientes.dto.EnderecoResponse;
import com.example.clientes.service.EnderecoService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/clientes/{clienteId}/enderecos")
public class EnderecoController {

    private final EnderecoService service;

    public EnderecoController(EnderecoService service) {
        this.service = service;
    }

    @GetMapping
    public Page<EnderecoResponse> listar(
            @PathVariable Long clienteId,
            @RequestParam(required = false) String uf,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return service.listar(clienteId, uf, pageable);
    }

    @PostMapping
    public ResponseEntity<EnderecoResponse> criar(
            @PathVariable Long clienteId,
            @Valid @RequestBody EnderecoRequest request,
            UriComponentsBuilder uriBuilder) {
        EnderecoResponse criado = service.criar(clienteId, request);
        URI location = uriBuilder
                .path("/api/v1/clientes/{clienteId}/enderecos/{id}")
                .buildAndExpand(clienteId, criado.id())
                .toUri();
        return ResponseEntity.created(location).body(criado);
    }

    @PatchMapping("/{enderecoId}/principal")
    public EnderecoResponse definirPrincipal(
            @PathVariable Long clienteId,
            @PathVariable Long enderecoId) {
        return service.definirPrincipal(clienteId, enderecoId);
    }

    @DeleteMapping("/{enderecoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(
            @PathVariable Long clienteId,
            @PathVariable Long enderecoId) {
        service.remover(clienteId, enderecoId);
    }
}
