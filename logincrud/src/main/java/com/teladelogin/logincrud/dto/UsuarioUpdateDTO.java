package com.teladelogin.logincrud.dto;

public record UsuarioUpdateDTO(
        String nome,
        String email,
        String senha
) {}