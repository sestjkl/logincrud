package com.teladelogin.logincrud.service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.teladelogin.logincrud.model.Usuario;
import com.teladelogin.logincrud.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
public class UsuarioService {

    private static final Logger log = LoggerFactory.getLogger(UsuarioService.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    private static final String CLIENT_ID = "690401635450-q8l6o1ktvcbucr6f938hgbqvt6obuauk.apps.googleusercontent.com";

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Usuario salvar(Usuario usuario) {
        if (usuario.getNome() != null &&
                (usuario.getNome().equalsIgnoreCase("admin") || usuario.getNome().equalsIgnoreCase("administrador"))) {
            throw new IllegalArgumentException("O nome de usuário 'admin' é reservado e não pode ser cadastrado.");
        }

        if (usuario.getNome() != null && usuarioRepository.findByNomeIgnoreCase(usuario.getNome()).isPresent()) {
            throw new IllegalArgumentException("Este nome de usuário já está em uso.");
        }

        if (usuario.getEmail() != null && usuarioRepository.findByEmailIgnoreCase(usuario.getEmail()).isPresent()) {
            throw new IllegalArgumentException("E-mail já cadastrado.");
        }

        usuario.setSenha(passwordEncoder.encode(usuario.getSenha()));

        return usuarioRepository.save(usuario);
    }

    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll();
    }

    public Optional<Usuario> buscarPorId(Long id) {
        return usuarioRepository.findById(id);
    }

    @Transactional
    public Optional<Usuario> atualizar(Long id, Usuario dados) {
        Optional<Usuario> existente = usuarioRepository.findById(id);

        if (existente.isEmpty()) {
            return Optional.empty();
        }

        Usuario usuario = existente.get();

        // Atualiza e valida e-mail (se informado)
        if (dados.getEmail() != null && !dados.getEmail().isBlank()) {
            String novoEmail = dados.getEmail().trim();
            Optional<Usuario> usuarioComMesmoEmail = usuarioRepository.findByEmailIgnoreCase(novoEmail);
            if (usuarioComMesmoEmail.isPresent() && !usuarioComMesmoEmail.get().getId().equals(id)) {
                throw new IllegalArgumentException("E-mail já cadastrado.");
            }
            usuario.setEmail(novoEmail);
        }

        // Atualiza e valida nome (se informado)
        if (dados.getNome() != null && !dados.getNome().isBlank()) {
            String novoNome = dados.getNome().trim();
            if (!usuario.getNome().equalsIgnoreCase(novoNome) &&
                    (novoNome.equalsIgnoreCase("admin") || novoNome.equalsIgnoreCase("administrador"))) {
                throw new IllegalArgumentException("O nome de usuário 'admin' é reservado.");
            }

            Optional<Usuario> usuarioComMesmoNome = usuarioRepository.findByNomeIgnoreCase(novoNome);
            if (usuarioComMesmoNome.isPresent() && !usuarioComMesmoNome.get().getId().equals(id)) {
                throw new IllegalArgumentException("Este nome de usuário já está em uso.");
            }
            usuario.setNome(novoNome);
        }

        // Atualiza campos complementares apenas se enviados (evita apagar dados existentes com null)
        if (dados.getCargo() != null) {
            usuario.setCargo(dados.getCargo().trim());
        }
        if (dados.getTelefone() != null) {
            usuario.setTelefone(dados.getTelefone().trim());
        }
        if (dados.getBiografia() != null) {
            usuario.setBiografia(dados.getBiografia().trim());
        }

        // Só atualiza a foto se uma nova foi enviada
        if (dados.getFotoUrl() != null && !dados.getFotoUrl().isBlank()) {
            usuario.setFotoUrl(dados.getFotoUrl());
        }

        // Criptografa a senha nova caso tenha sido informada
        if (dados.getSenha() != null && !dados.getSenha().isBlank()) {
            usuario.setSenha(passwordEncoder.encode(dados.getSenha()));
        }

        return Optional.of(usuarioRepository.save(usuario));
    }

    public boolean deletar(Long id) {
        if (usuarioRepository.existsById(id)) {
            usuarioRepository.deleteById(id);
            return true;
        }
        return false;
    }

    // ==========================================
    // PROCESSAMENTO E AUTO-CADASTRO GOOGLE
    // ==========================================
    public Usuario processarLoginGoogle(String idTokenString) {
        try {
            log.info("Iniciando a verificação do token do Google...");

            GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), new GsonFactory())
                    .setAudience(Collections.singletonList(CLIENT_ID))
                    .build();

            GoogleIdToken idToken = verifier.verify(idTokenString);

            if (idToken != null) {
                GoogleIdToken.Payload payload = idToken.getPayload();

                String email = payload.getEmail();
                String nome = (String) payload.get("name");

                log.info("Token do Google verificado com sucesso para o e-mail: {}", email);

                return usuarioRepository.findByEmailIgnoreCase(email)
                        .map(usuarioExistente -> {
                            log.info("Usuário já cadastrado no banco. Realizando login: {}", email);
                            return usuarioExistente;
                        })
                        .orElseGet(() -> {
                            log.info("Usuário não encontrado. Criando novo cadastro automático para: {}", email);
                            Usuario novoUsuario = new Usuario();
                            novoUsuario.setNome(nome != null ? nome : "Usuário Google");
                            novoUsuario.setEmail(email);
                            novoUsuario.setSenha(passwordEncoder.encode("GOOGLE_OAUTH_USER_DEFAULT"));
                            return usuarioRepository.save(novoUsuario);
                        });
            } else {
                log.warn("A verificação retornou um token nulo (inválido ou expirado).");
                throw new IllegalArgumentException("Token do Google inválido.");
            }
        } catch (Exception e) {
            log.error("Erro crítico ao processar autenticação com o Google: {}", e.getMessage(), e);
            throw new RuntimeException("Erro ao processar autenticação com o Google: " + e.getMessage());
        }
    }
}