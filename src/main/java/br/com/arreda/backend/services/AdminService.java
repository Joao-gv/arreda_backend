package br.com.arreda.backend.services;


import br.com.arreda.backend.dto.MotoristaCnhStatusDTO;
import br.com.arreda.backend.dto.PaginaDTO;
import br.com.arreda.backend.dto.admin.AdminMetricasDTO;
import br.com.arreda.backend.dto.admin.AdminMotoristaPendenteDTO;
import br.com.arreda.backend.dto.admin.AdminUsuarioDTO;
import br.com.arreda.backend.dto.admin.AprovarCnhDTO;
import br.com.arreda.backend.dto.admin.ArquivoCnhDTO;
import br.com.arreda.backend.dto.admin.RejeitarCnhDTO;
import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.enums.StatusCarona;
import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.exception.RecursoNaoEncontradoException;
import br.com.arreda.backend.exception.RegraDeNegocioException;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.CaronaRepository;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import br.com.arreda.backend.repositories.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminService {
    /*
     * S8-07 (máquina de estados da CNH): o painel lê o enum `StatusCnh`
     * gravado no PerfilMotorista.
     * S8-08 (moderação): aprovar/rejeitar a CNH com auditoria e e-mail.
     */

    private final UsuarioRepository usuarioRepository;
    private final PerfilMotoristaRepository perfilMotoristaRepository;
    private final CaronaRepository caronaRepository;
    private final EmailService emailService;
    private final ArmazenamentoCnh armazenamentoCnh;

    public PaginaDTO<AdminUsuarioDTO> listarUsuarios(String busca, PapelUsuario papel, Pageable pageable) {
        String termo = (busca == null ? "" : busca.trim());
        var pagina = usuarioRepository.buscarParaAdmin(termo, papel, pageable)
                .map(this::paraUsuarioDTO);
        return PaginaDTO.de(pagina);
    }

    public PaginaDTO<AdminMotoristaPendenteDTO> listarMotoristasPendentes(Pageable pageable) {
        var pagina = perfilMotoristaRepository.findByStatusCnhAndArquivoCnhIsNotNullAndArquivoCnhVersoIsNotNull(
                        StatusCnh.PENDENTE, pageable)
                .map(this::paraMotoristaDTO);
        return PaginaDTO.de(pagina);
    }

    public AdminMetricasDTO obterMetricas() {
        YearMonth mesAtual = YearMonth.now();
        LocalDateTime inicioDoMes = mesAtual.atDay(1).atStartOfDay();
        LocalDateTime inicioDoProximoMes = mesAtual.plusMonths(1).atDay(1).atStartOfDay();

        return new AdminMetricasDTO(
                usuarioRepository.count(),
                perfilMotoristaRepository.countByStatusCnh(StatusCnh.APROVADA),
                caronaRepository.contarCaronasNoPeriodo(inicioDoMes, inicioDoProximoMes),
                caronaRepository.countByStatus(StatusCarona.CONCLUIDA)
        );
    }

    /** Moderação S8-08: aprovar a CNH com a validade conferida pela coordenação. */
    @Transactional
    public MotoristaCnhStatusDTO aprovarCnh(Long perfilMotoristaId, AprovarCnhDTO dto, Usuario admin) {
        PerfilMotorista perfil = buscarPerfil(perfilMotoristaId);
        if (!temCnhCompleta(perfil)) {
            throw new RegraDeNegocioException("O motorista ainda não enviou as duas imagens da CNH.");
        }

        perfil.setStatusCnh(StatusCnh.APROVADA);
        perfil.setValidadeCnh(dto.validadeCnh());
        perfil.setMotivoRejeicao(null);
        perfil.setAvaliadoPor(admin);
        perfil.setAvaliadoEm(LocalDateTime.now());
        PerfilMotorista salvo = perfilMotoristaRepository.save(perfil);

        notificarMotorista(salvo, "Sua CNH foi aprovada | Arreda",
                "/templates/email-cnh-aprovada.html",
                Map.of("nome", nomeMotorista(salvo),
                        "validadeCnh", salvo.getValidadeCnh().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))));
        return paraStatusDTO(salvo);
    }

    /** Moderação S8-08: rejeitar a CNH com motivo obrigatório. */
    @Transactional
    public MotoristaCnhStatusDTO rejeitarCnh(Long perfilMotoristaId, RejeitarCnhDTO dto, Usuario admin) {
        PerfilMotorista perfil = buscarPerfil(perfilMotoristaId);
        if (!temCnhCompleta(perfil)) {
            throw new RegraDeNegocioException("O motorista ainda não enviou as duas imagens da CNH.");
        }

        perfil.setStatusCnh(StatusCnh.REJEITADA);
        perfil.setMotivoRejeicao(dto.motivo().trim());
        perfil.setAvaliadoPor(admin);
        perfil.setAvaliadoEm(LocalDateTime.now());
        PerfilMotorista salvo = perfilMotoristaRepository.save(perfil);

        notificarMotorista(salvo, "Sua CNH foi rejeitada | Arreda",
                "/templates/email-cnh-rejeitada.html",
                Map.of("nome", nomeMotorista(salvo), "motivo", salvo.getMotivoRejeicao()));
        return paraStatusDTO(salvo);
    }

    /** Moderação S8-08: arquivo da CNH, acessível somente pela coordenação. */
    @Transactional(readOnly = true)
    public ArquivoCnhDTO buscarArquivoCnh(Long perfilMotoristaId) {
        return buscarArquivoCnh(perfilMotoristaId, "frente");
    }

    @Transactional(readOnly = true)
    public ArquivoCnhDTO buscarArquivoCnh(Long perfilMotoristaId, String lado) {
        PerfilMotorista perfil = buscarPerfil(perfilMotoristaId);
        String chave = switch (lado.toLowerCase(java.util.Locale.ROOT)) {
            case "frente" -> perfil.getArquivoCnh();
            case "verso" -> perfil.getArquivoCnhVerso();
            default -> throw new RegraDeNegocioException("Informe o lado frente ou verso da CNH.");
        };
        if (chave == null) {
            throw new RecursoNaoEncontradoException("Este motorista ainda não enviou as duas imagens da CNH.");
        }

        try {
            byte[] conteudo = armazenamentoCnh.ler(chave);
            if (conteudo == null) {
                throw new RecursoNaoEncontradoException("Arquivo da CNH não encontrado.");
            }
            return new ArquivoCnhDTO(conteudo, contentTypeDaChave(chave));
        } catch (RecursoNaoEncontradoException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível ler o arquivo da CNH.", e);
        }
    }

    private PerfilMotorista buscarPerfil(Long perfilMotoristaId) {
        return perfilMotoristaRepository.findById(perfilMotoristaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Perfil de motorista não encontrado."));
    }

    private boolean temCnhCompleta(PerfilMotorista perfil) {
        return perfil.getArquivoCnh() != null && perfil.getArquivoCnhVerso() != null;
    }

    private void notificarMotorista(PerfilMotorista perfil, String assunto, String template, Map<String, String> variaveis) {
        Usuario motorista = perfil.getUsuario();
        if (motorista == null || !motorista.isAtivo()) {
            return; // conta excluída/anonimizada não recebe e-mail
        }
        try {
            emailService.enviar(motorista.getEmail(), assunto, TemplateEmail.renderizar(template, variaveis));
        } catch (RuntimeException e) {
            // falha de e-mail não desfaz a moderação
        }
    }

    private String nomeMotorista(PerfilMotorista perfil) {
        return perfil.getUsuario() != null ? perfil.getUsuario().getNome() : "";
    }

    private String contentTypeDaChave(String chave) {
        return chave.toLowerCase().endsWith(".png") ? "image/png" : "image/jpeg";
    }

    private AdminUsuarioDTO paraUsuarioDTO(Usuario usuario) {
        return new AdminUsuarioDTO(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getTelefone(),
                usuario.getPapel().name(),
                usuario.isEmailVerificado(),
                usuario.getPerfilMotorista() != null,
                usuario.getCreatedAt()
        );
    }

    private AdminMotoristaPendenteDTO paraMotoristaDTO(PerfilMotorista perfil) {
        Usuario usuario = perfil.getUsuario();
        return new AdminMotoristaPendenteDTO(
                perfil.getId(),
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                perfil.getCnh(),
                perfil.getValidadeCnh(),
                perfil.getStatusCnh()
        );
    }

    private MotoristaCnhStatusDTO paraStatusDTO(PerfilMotorista perfil) {
        boolean enviada = temCnhCompleta(perfil);
        return new MotoristaCnhStatusDTO(
                enviada ? perfil.getStatusCnh() : StatusCnh.NAO_ENVIADA,
                enviada ? perfil.getMotivoRejeicao() : null,
                perfil.getValidadeCnh(),
                enviada ? perfil.getAvaliadoEm() : null
        );
    }
}
