package com.seuprojeto.logincrud.dto;

public record UsuarioUpdateDTO(
        String nome,
        String email,
        String senha // opcional na edição
) {}