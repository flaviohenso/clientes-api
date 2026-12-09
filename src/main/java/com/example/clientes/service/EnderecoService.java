package com.example.clientes.service;

import com.example.clientes.domain.Cliente;
import com.example.clientes.domain.Endereco;
import com.example.clientes.dto.EnderecoRequest;
import com.example.clientes.dto.EnderecoResponse;
import com.example.clientes.exception.ClienteInativoException;
import com.example.clientes.exception.ClienteNaoEncontradoException;
import com.example.clientes.exception.EnderecoNaoEncontradoException;
import com.example.clientes.exception.LimiteEnderecosExcedidoException;
import com.example.clientes.repository.ClienteRepository;
import com.example.clientes.repository.EnderecoRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@Transactional(readOnly = true)
public class EnderecoService {

    public static final int LIMITE_ENDERECOS = 10;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MIN_PAGE_SIZE = 1;
    public static final int MAX_PAGE_SIZE = 50;

    private static final Pattern CEP_DIGITOS = Pattern.compile("\\d{8}");
    private static final Set<String> UFS_VALIDAS = Set.of(
            "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO",
            "MA", "MT", "MS", "MG", "PA", "PB", "PR", "PE", "PI",
            "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO"
    );

    private final ClienteRepository clienteRepository;
    private final EnderecoRepository enderecoRepository;

    public EnderecoService(ClienteRepository clienteRepository, EnderecoRepository enderecoRepository) {
        this.clienteRepository = clienteRepository;
        this.enderecoRepository = enderecoRepository;
    }

    public Page<EnderecoResponse> listar(Long clienteId, String uf, Pageable pageable) {
        if (!clienteRepository.existsById(clienteId)) {
            throw new ClienteNaoEncontradoException(clienteId);
        }

        Pageable pageableEfetivo = normalizarPageable(pageable);

        if (uf != null && !uf.isBlank()) {
            String ufNormalizada = normalizarEValidarUf(uf);
            return enderecoRepository.findByClienteIdAndUf(clienteId, ufNormalizada, pageableEfetivo)
                    .map(this::toResponse);
        }

        return enderecoRepository.findByClienteId(clienteId, pageableEfetivo)
                .map(this::toResponse);
    }

    @Transactional
    public EnderecoResponse criar(Long clienteId, EnderecoRequest request) {
        Cliente cliente = buscarClienteComLock(clienteId);
        if (!cliente.isAtivo()) {
            throw new ClienteInativoException(clienteId);
        }

        String cepNormalizado = normalizarEValidarCep(request.cep());
        String ufNormalizada = normalizarEValidarUf(request.uf());

        long totalAtual = enderecoRepository.countByClienteId(clienteId);
        if (totalAtual >= LIMITE_ENDERECOS) {
            throw new LimiteEnderecosExcedidoException(
                    "Cliente %d já atingiu o limite máximo de %d endereços".formatted(clienteId, LIMITE_ENDERECOS));
        }

        boolean seraPrincipal = totalAtual == 0 || Boolean.TRUE.equals(request.principal());
        if (seraPrincipal && totalAtual > 0) {
            enderecoRepository.desmarcarPrincipalPorClienteId(clienteId);
        }

        Endereco endereco = new Endereco(
                clienteId,
                cepNormalizado,
                request.logradouro().trim(),
                request.numero().trim(),
                normalizarComplemento(request.complemento()),
                request.bairro().trim(),
                request.cidade().trim(),
                ufNormalizada,
                seraPrincipal
        );

        Endereco salvo = enderecoRepository.save(endereco);
        return toResponse(salvo);
    }

    @Transactional
    public EnderecoResponse definirPrincipal(Long clienteId, Long enderecoId) {
        Cliente cliente = buscarClienteComLock(clienteId);
        if (!cliente.isAtivo()) {
            throw new ClienteInativoException(clienteId);
        }

        Endereco endereco = enderecoRepository.findByIdAndClienteId(enderecoId, clienteId)
                .orElseThrow(() -> new EnderecoNaoEncontradoException(enderecoId));

        if (!endereco.isPrincipal()) {
            enderecoRepository.desmarcarPrincipalPorClienteId(clienteId);
            endereco.marcarComoPrincipal();
            endereco = enderecoRepository.save(endereco);
        }

        return toResponse(endereco);
    }

    @Transactional
    public void remover(Long clienteId, Long enderecoId) {
        buscarClienteComLock(clienteId);

        Endereco endereco = enderecoRepository.findByIdAndClienteId(enderecoId, clienteId)
                .orElseThrow(() -> new EnderecoNaoEncontradoException(enderecoId));

        boolean eraPrincipal = endereco.isPrincipal();
        enderecoRepository.delete(endereco);
        enderecoRepository.flush();

        if (eraPrincipal) {
            enderecoRepository.findFirstByClienteIdOrderByIdDesc(clienteId)
                    .ifPresent(novoPrincipal -> {
                        novoPrincipal.marcarComoPrincipal();
                        enderecoRepository.save(novoPrincipal);
                    });
        }
    }

    private Cliente buscarClienteComLock(Long clienteId) {
        return clienteRepository.findByIdForUpdate(clienteId)
                .orElseThrow(() -> new ClienteNaoEncontradoException(clienteId));
    }

    private String normalizarEValidarCep(String cep) {
        if (cep == null || cep.isBlank()) {
            throw new IllegalArgumentException("CEP é obrigatório");
        }
        String normalizado = cep.trim().replaceAll("[\\s-]+", "");
        if (!CEP_DIGITOS.matcher(normalizado).matches()) {
            throw new IllegalArgumentException("CEP inválido: deve conter exatamente 8 dígitos");
        }
        return normalizado;
    }

    private String normalizarEValidarUf(String uf) {
        if (uf == null || uf.isBlank()) {
            throw new IllegalArgumentException("UF é obrigatória");
        }
        String normalizada = uf.trim().toUpperCase(Locale.ROOT);
        if (!UFS_VALIDAS.contains(normalizada)) {
            throw new IllegalArgumentException("UF inválida: %s".formatted(uf.trim()));
        }
        return normalizada;
    }

    private String normalizarComplemento(String complemento) {
        if (complemento == null) {
            return null;
        }
        String trimmed = complemento.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Pageable normalizarPageable(Pageable pageable) {
        Sort defaultSort = Sort.by(Sort.Direction.ASC, "id");
        if (pageable == null || pageable.isUnpaged()) {
            return PageRequest.of(0, DEFAULT_PAGE_SIZE, defaultSort);
        }
        int pageNumber = Math.max(0, pageable.getPageNumber());
        int pageSize = Math.clamp(pageable.getPageSize(), MIN_PAGE_SIZE, MAX_PAGE_SIZE);
        Sort sort = pageable.getSort().isSorted() ? pageable.getSort() : defaultSort;
        return PageRequest.of(pageNumber, pageSize, sort);
    }

    private EnderecoResponse toResponse(Endereco endereco) {
        return new EnderecoResponse(
                endereco.getId(),
                endereco.getClienteId(),
                endereco.getCep(),
                endereco.getLogradouro(),
                endereco.getNumero(),
                endereco.getComplemento(),
                endereco.getBairro(),
                endereco.getCidade(),
                endereco.getUf(),
                endereco.isPrincipal()
        );
    }
}
