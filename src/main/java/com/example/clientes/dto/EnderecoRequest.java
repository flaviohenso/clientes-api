package com.example.clientes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EnderecoRequest(
        @NotBlank(message = "CEP é obrigatório")
        @Pattern(regexp = "^\\d{5}-?\\d{3}$", message = "CEP deve conter 8 dígitos")
        String cep,

        @NotBlank(message = "Logradouro é obrigatório")
        @Size(max = 120, message = "Logradouro deve ter no máximo 120 caracteres")
        String logradouro,

        @NotBlank(message = "Número é obrigatório")
        @Size(max = 20, message = "Número deve ter no máximo 20 caracteres")
        String numero,

        @Size(max = 80, message = "Complemento deve ter no máximo 80 caracteres")
        String complemento,

        @NotBlank(message = "Bairro é obrigatório")
        @Size(max = 80, message = "Bairro deve ter no máximo 80 caracteres")
        String bairro,

        @NotBlank(message = "Cidade é obrigatória")
        @Size(max = 80, message = "Cidade deve ter no máximo 80 caracteres")
        String cidade,

        @NotBlank(message = "UF é obrigatória")
        @Pattern(
                regexp = "(?i)^(AC|AL|AP|AM|BA|CE|DF|ES|GO|MA|MT|MS|MG|PA|PB|PR|PE|PI|RJ|RN|RS|RO|RR|SC|SP|SE|TO)$",
                message = "UF inválida"
        )
        String uf,

        Boolean principal
) {
    public EnderecoRequest {
        cep = cep == null ? null : cep.trim();
        logradouro = logradouro == null ? null : logradouro.trim();
        numero = numero == null ? null : numero.trim();
        complemento = complemento == null ? null : complemento.trim();
        bairro = bairro == null ? null : bairro.trim();
        cidade = cidade == null ? null : cidade.trim();
        uf = uf == null ? null : uf.trim();
        principal = principal != null ? principal : Boolean.FALSE;
    }

    public boolean isPrincipal() {
        return Boolean.TRUE.equals(principal);
    }
}
