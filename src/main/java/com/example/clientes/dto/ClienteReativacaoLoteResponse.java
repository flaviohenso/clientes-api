package com.example.clientes.dto;

import java.util.List;

public record ClienteReativacaoLoteResponse(int totalProcessados, List<Long> idsReativados) {
}
