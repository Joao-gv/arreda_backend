package br.com.arreda.backend.services;

import br.com.arreda.backend.dto.MotoristaCnhStatusDTO;
import br.com.arreda.backend.dto.PerfilMotoristaCreateDTO;
import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.exception.RecursoNaoEncontradoException;
import br.com.arreda.backend.exception.RegraDeNegocioException;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import br.com.arreda.backend.repositories.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class PerfilMotoristaService {
    private final PerfilMotoristaRepository perfilRepository;
    private final UsuarioRepository usuarioRepository;
    private final CnhService cnhService;

    @Transactional
    public MotoristaCnhStatusDTO criarPerfil(PerfilMotoristaCreateDTO dto, String emailUsuarioLogado,
                                             MultipartFile frente, MultipartFile verso) {
        Usuario usuario = usuarioRepository.findByEmail(emailUsuarioLogado)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuario não encontrado."));
        if (perfilRepository.findByUsuarioId(usuario.getId()).isPresent()) {
            throw new RegraDeNegocioException("Você já possui um perfil de motorista cadastrado.");
        }

        PerfilMotorista perfil = new PerfilMotorista();
        perfil.setCnh(dto.cnh());
        perfil.setValidadeCnh(dto.validadeCnh());
        perfil.setUsuario(usuario);
        perfil.setStatusCnh(StatusCnh.PENDENTE);
        perfilRepository.save(perfil);

        return cnhService.enviarCnh(usuario, frente, verso);
    }
}
