package br.com.arreda.backend.services;

import br.com.arreda.backend.dto.PaginaDTO;
import br.com.arreda.backend.dto.admin.AdminMetricasDTO;
import br.com.arreda.backend.dto.admin.AdminUsuarioDTO;
import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.enums.StatusCarona;
import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.CaronaRepository;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import br.com.arreda.backend.repositories.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PerfilMotoristaRepository perfilMotoristaRepository;

    @Mock
    private CaronaRepository caronaRepository;

    @InjectMocks
    private AdminService adminService;

    @Test
    @DisplayName("Métricas reúnem os quatro números vindos dos repositories")
    void deveMontarMetricas() {
        // Preparar
        when(usuarioRepository.count()).thenReturn(12L);
        when(perfilMotoristaRepository.countByStatusCnh(StatusCnh.APROVADA)).thenReturn(4L);
        when(caronaRepository.contarCaronasNoPeriodo(any(), any())).thenReturn(7L);
        when(caronaRepository.countByStatus(StatusCarona.CONCLUIDA)).thenReturn(3L);

        // Executar
        AdminMetricasDTO metricas = adminService.obterMetricas();

        // Verificar
        assertEquals(12L, metricas.totalUsuarios());
        assertEquals(4L, metricas.motoristasAprovados());
        assertEquals(7L, metricas.caronasNoMes());
        assertEquals(3L, metricas.caronasConcluidas());
    }

    @Test
    @DisplayName("Busca nula vira texto vazio antes de chegar ao repository")
    void deveTrocarBuscaNulaPorVazio() {
        // Preparar
        Pageable pageable = PageRequest.of(0, 20);
        when(usuarioRepository.buscarParaAdmin(eq(""), eq(null), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        // Executar
        adminService.listarUsuarios(null, null, pageable);

        // Verificar
        verify(usuarioRepository).buscarParaAdmin("", null, pageable);
    }

    @Test
    @DisplayName("Usuário vira DTO com papel e indicação de motorista")
    void deveConverterUsuarioParaDTO() {
        // Preparar
        Pageable pageable = PageRequest.of(0, 20);
        Usuario motorista = criarUsuario(1L, "Maria", PapelUsuario.USUARIO);
        motorista.setPerfilMotorista(new PerfilMotorista());
        Usuario admin = criarUsuario(2L, "Carlos", PapelUsuario.ADMIN);

        when(usuarioRepository.buscarParaAdmin("maria", null, pageable))
                .thenReturn(new PageImpl<>(List.of(motorista, admin), pageable, 2));

        // Executar
        PaginaDTO<AdminUsuarioDTO> pagina = adminService.listarUsuarios("maria", null, pageable);

        // Verificar
        assertEquals(2, pagina.totalElements());
        assertEquals(1, pagina.totalPages());

        AdminUsuarioDTO primeiro = pagina.content().get(0);
        assertEquals("Maria", primeiro.nome());
        assertEquals("USUARIO", primeiro.papel());
        assertTrue(primeiro.ehMotorista());

        AdminUsuarioDTO segundo = pagina.content().get(1);
        assertEquals("ADMIN", segundo.papel());
        assertFalse(segundo.ehMotorista());
    }

    private Usuario criarUsuario(Long id, String nome, PapelUsuario papel) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNome(nome);
        usuario.setEmail(nome.toLowerCase() + "@aluno.ifmg.edu.br");
        usuario.setTelefone("31999999999");
        usuario.setSenhaHash("hash-que-nunca-deve-sair");
        usuario.setPapel(papel);
        return usuario;
    }
}
