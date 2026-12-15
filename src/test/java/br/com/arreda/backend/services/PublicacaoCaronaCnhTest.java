package br.com.arreda.backend.services;

import br.com.arreda.backend.dto.CaronaCreateDTO;
import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.exception.RegraDeNegocioException;
import br.com.arreda.backend.models.Carona;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.models.Veiculo;
import br.com.arreda.backend.repositories.CaronaRepository;
import br.com.arreda.backend.repositories.ParticipacaoCaronaRepository;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import br.com.arreda.backend.repositories.VeiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Regra da S8-07: só publica carona quem tem CNH APROVADA pela coordenação.
 * Perfis antigos sem status (null) também são bloqueados — fail-closed.
 */
@ExtendWith(MockitoExtension.class)
class PublicacaoCaronaCnhTest {

    @Mock
    private CaronaRepository caronaRepository;

    @Mock
    private ParticipacaoCaronaRepository participacaoCaronaRepository;

    @Mock
    private VeiculoRepository veiculoRepository;

    @Mock
    private PerfilMotoristaRepository perfilMotoristaRepository;

    @Mock
    private NotificacaoCancelamentoCaronaService notificacaoCancelamentoCaronaService;

    @InjectMocks
    private CaronaService caronaService;

    private Usuario usuario;
    private PerfilMotorista perfil;
    private Veiculo veiculo;
    private CaronaCreateDTO dto;

    @BeforeEach
    void preparar() {
        usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail("motorista@academico.ifmg.edu.br");

        perfil = new PerfilMotorista();
        perfil.setId(10L);
        perfil.setCnh("01234567890");
        perfil.setValidadeCnh(java.time.LocalDate.now().plusYears(3));
        perfil.setUsuario(usuario);
        perfil.setStatusCnh(StatusCnh.PENDENTE);

        veiculo = new Veiculo();
        veiculo.setId(20L);
        veiculo.setPerfilMotorista(perfil);
        veiculo.setCapacidadePassageiros(4);

        dto = new CaronaCreateDTO("IFMG", "Belo Horizonte",
                LocalDateTime.now().plusDays(7), 10.0f, 2, 20L);
    }

    private void montarCaminhoFelizDosMocks() {
        lenient().when(perfilMotoristaRepository.findByUsuarioId(1L)).thenReturn(Optional.of(perfil));
        lenient().when(veiculoRepository.findById(20L)).thenReturn(Optional.of(veiculo));
        lenient().when(caronaRepository.save(any(Carona.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));
        lenient().when(participacaoCaronaRepository.save(any()))
                .thenAnswer(invocacao -> invocacao.getArgument(0));
    }

    @Test
    @DisplayName("CNH PENDENTE bloqueia a publicação com mensagem clara")
    void deveBloquearPublicacaoComCnhPendente() {
        montarCaminhoFelizDosMocks();

        RegraDeNegocioException excecao = assertThrows(RegraDeNegocioException.class,
                () -> caronaService.publicarCarona(dto, usuario));

        assertTrue(excecao.getMessage().contains("CNH"),
                "mensagem deve explicar o problema da CNH: " + excecao.getMessage());
    }

    @Test
    @DisplayName("CNH REJEITADA também bloqueia a publicação")
    void deveBloquearPublicacaoComCnhRejeitada() {
        perfil.setStatusCnh(StatusCnh.REJEITADA);
        montarCaminhoFelizDosMocks();

        assertThrows(RegraDeNegocioException.class,
                () -> caronaService.publicarCarona(dto, usuario));
    }

    @Test
    @DisplayName("Perfil antigo sem status definido (null) é bloqueado — fail-closed")
    void deveBloquearPerfilSemStatus() {
        perfil.setStatusCnh(null);
        montarCaminhoFelizDosMocks();

        assertThrows(RegraDeNegocioException.class,
                () -> caronaService.publicarCarona(dto, usuario));
    }

    @Test
    @DisplayName("CNH APROVADA publica normalmente")
    void devePublicarComCnhAprovada() {
        perfil.setStatusCnh(StatusCnh.APROVADA);
        perfil.setArquivoCnh("cnh/frente.jpg");
        perfil.setArquivoCnhVerso("cnh/verso.jpg");
        montarCaminhoFelizDosMocks();

        Carona carona = caronaService.publicarCarona(dto, usuario);

        assertTrue(carona != null && carona.getStatus() == br.com.arreda.backend.enums.StatusCarona.ATIVA);
    }
}
