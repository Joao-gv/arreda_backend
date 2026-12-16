package br.com.arreda.backend.services;

import br.com.arreda.backend.dto.UsuarioCreateDTO;
import br.com.arreda.backend.exception.RegraDeNegocioException;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import br.com.arreda.backend.dto.UsuarioUpdateDTO;
import br.com.arreda.backend.exception.RecursoNaoEncontradoException;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder; // Escrito corretamente e injetado pelo Lombok
    private final ConfirmacaoEmailService confirmacaoEmailService;
    private final FotoPerfilService fotoPerfilService;

    @Transactional
    public Usuario salvarUsuario(UsuarioCreateDTO dto) {
        return salvarUsuario(dto, null);
    }

    @Transactional
    public Usuario salvarUsuario(UsuarioCreateDTO dto, MultipartFile foto) {

        // 1. Formata o e-mail para minúsculas
        String emailFormatado = dto.email().toLowerCase().trim();

        // 2. Verifica se o e-mail já existe
        if (repository.existsByEmail(emailFormatado)) {
            throw new RegraDeNegocioException("O e-mail informado já está cadastrado.");
        }

        // 3. Criptografa a senha
        String senhaCriptografada = passwordEncoder.encode(dto.senha());

        // 4. Mapeia os dados do DTO para a Entidade
        Usuario usuario = new Usuario();
        usuario.setNome(dto.nome());
        usuario.setEmail(emailFormatado);
        usuario.setSenhaHash(senhaCriptografada);
        usuario.setTelefone(dto.telefone());

        // 5. Salva o usuário (nasce com emailVerificado = false)
        Usuario salvo = repository.save(usuario);

        // 6. A foto é opcional e usa a mesma validação e armazenamento do perfil autenticado.
        // Se ela for inválida, a transação do cadastro é revertida antes do envio do e-mail.
        if (foto != null && !foto.isEmpty()) {
            fotoPerfilService.atualizarFoto(salvo.getId(), foto);
        }

        // 7. Envia o link de confirmação de e-mail (assíncrono; falhas não derrubam o cadastro)
        confirmacaoEmailService.enviarConfirmacao(salvo);
        return salvo;
    }

    @Transactional
    public Usuario atualizarPerfil(Long id, UsuarioUpdateDTO dto) {
        // Recarrega do banco: o usuário que vem do filtro JWT está "solto" (detached)
        Usuario usuario = repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));

        // Só nome e telefone são editáveis aqui. E-mail, senha e id nunca são tocados.
        usuario.setNome(dto.nome().trim());
        usuario.setTelefone(dto.telefone());

        return repository.save(usuario);
    }
}
