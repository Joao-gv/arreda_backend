package br.com.arreda.backend.services;


import br.com.arreda.backend.dto.PaginaDTO;
import br.com.arreda.backend.dto.admin.AdminMetricasDTO;
import br.com.arreda.backend.dto.admin.AdminMotoristaPendenteDTO;
import br.com.arreda.backend.dto.admin.AdminUsuarioDTO;
import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.enums.StatusCarona;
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

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminService {
    /*
     * ATENÇÃO, S8-07 (máquina de estados da CNH):
     * - As consultas do painel contam motoristas pelo campo `statusValidacao`
     *   do PerfilMotorista usando os valores PENDENTE, APROVADO e REJEITADO.
     * - Use exatamente esses nomes ao gravar o status na S8-07.
     * - Se o campo trocar de String para enum, atualize estas constantes
     *   e os métodos `findByStatusValidacao` e `countByStatusValidacao`
     *   do PerfilMotoristaRepository para receber o enum.
     */
    public static final String STATUS_CNH_PENDENTE = "PENDENTE";
    public static final String STATUS_CNH_APROVADO = "APROVADO";
    public static final String STATUS_CNH_REJEITADO = "REJEITADO";

    private final UsuarioRepository usuarioRepository;
    private final PerfilMotoristaRepository perfilMotoristaRepository;
    private final CaronaRepository caronaRepository;

    public PaginaDTO<AdminUsuarioDTO> listarUsuarios(String busca, PapelUsuario papel, Pageable pageable) {
        String termo = (busca == null ? "" : busca.trim());
        var pagina = usuarioRepository.buscarParaAdmin(termo, papel, pageable)
                .map(this::paraUsuarioDTO);
        return PaginaDTO.de(pagina);
    }

    public PaginaDTO<AdminMotoristaPendenteDTO> listarMotoristasPendentes(Pageable pageable) {
        var pagina = perfilMotoristaRepository.findByStatusValidacao(STATUS_CNH_PENDENTE, pageable)
                .map(this::paraMotoristaDTO);
        return PaginaDTO.de(pagina);
    }

    public AdminMetricasDTO obterMetricas() {
        YearMonth mesAtual = YearMonth.now();
        LocalDateTime inicioDoMes = mesAtual.atDay(1).atStartOfDay();
        LocalDateTime inicioDoProximoMes = mesAtual.plusMonths(1).atDay(1).atStartOfDay();

        return new AdminMetricasDTO(
                usuarioRepository.count(),
                perfilMotoristaRepository.countByStatusValidacao(STATUS_CNH_APROVADO),
                caronaRepository.contarCaronasNoPeriodo(inicioDoMes, inicioDoProximoMes),
                caronaRepository.countByStatus(StatusCarona.CONCLUIDA)
        );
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
                perfil.getStatusValidacao()
        );
    }
}
