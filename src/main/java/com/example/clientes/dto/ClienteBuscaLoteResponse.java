package com.example.clientes.dto;

import java.util.List;

public record ClienteBuscaLoteResponse(
        List<ClienteResponse> encontrados,
        List<Long> naoEncontrados,
        int totalSolicitados,
        int totalEncontrados
) {
}
