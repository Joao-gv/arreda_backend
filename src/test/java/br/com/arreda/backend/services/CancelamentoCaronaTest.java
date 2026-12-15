package br.com.arreda.backend.services;

import br.com.arreda.backend.dto.MotivoCancelamentoDTO;
import br.com.arreda.backend.enums.StatusCarona;
import br.com.arreda.backend.enums.StatusParticipacao;
import br.com.arreda.backend.enums.TipoParticipacao;
import br.com.arreda.backend.exception.RegraDeNegocioException;
import br.com.arreda.backend.models.Carona;
import br.com.arreda.backend.models.ParticipacaoCarona;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.CaronaRepository;
import br.com.arreda.backend.repositories.ParticipacaoCaronaRepository;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import br.com.arreda.backend.repositories.VeiculoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CancelamentoCaronaTest {

    @Mock private CaronaRepository caronaRepository;
    @Mock private ParticipacaoCaronaRepository participacaoRepository;
    @Mock private VeiculoRepository veiculoRepository;
    @Mock private PerfilMotoristaRepository perfilMotoristaRepository;
    @Mock private NotificacaoCancelamentoCaronaService notificacaoService;
    @InjectMocks private CaronaService service;

    private Carona carona;
    private Usuario motorista;
    private Usuario passageiro;
    private ParticipacaoCarona participacao;
    private final MotivoCancelamentoDTO motivo = new MotivoCancelamentoDTO("Imprevisto pessoal");

    @BeforeEach
    void preparar() {
        motorista = new Usuario();
        motorista.setId(1L);
        motorista.setNome("Motorista");
        motorista.setEmail("motorista@ifmg.edu.br");
        passageiro = new Usuario();
        passageiro.setId(2L);
        passageiro.setNome("Passageiro");
        passageiro.setEmail("passageiro@ifmg.edu.br");

        PerfilMotorista perfil = new PerfilMotorista();
        perfil.setUsuario(motorista);
        carona = new Carona();
        carona.setId(10L);
        carona.setOrigem("Campus");
        carona.setDestino("Centro");
        carona.setDataHoraPartida(LocalDateTime.now().plusDays(1));
        carona.setPerfilMotorista(perfil);
        carona.setStatus(StatusCarona.LOTADA);
        carona.setVagasDisponiveis(0);

        participacao = criarParticipacao(20L, StatusParticipacao.CONFIRMADO);
        when(caronaRepository.findById(10L)).thenReturn(Optional.of(carona));
    }

    private ParticipacaoCarona criarParticipacao(Long id, StatusParticipacao status) {
        ParticipacaoCarona p = new ParticipacaoCarona();
        p.setId(id);
        p.setCarona(carona);
        p.setUsuario(passageiro);
        p.setTipo(TipoParticipacao.PASSAGEIRO);
        p.setStatus(status);
        return p;
    }

    @Test
    void passageiroCancelaParticipacaoERecebeMotoristaNotificacaoComMotivo() {
        when(participacaoRepository.findByUsuarioIdAndCaronaId(2L, 10L))
                .thenReturn(Optional.of(participacao));

        service.cancelarParticipacaoPeloPassageiro(10L, 2L, motivo);

        assertEquals(StatusParticipacao.CANCELADO, participacao.getStatus());
        assertEquals(1, carona.getVagasDisponiveis());
        assertEquals(StatusCarona.ATIVA, carona.getStatus());
        verify(notificacaoService).notificarCancelamentoPeloPassageiro(participacao, "Imprevisto pessoal");
    }

    @Test
    void passageiroNaoPodeCancelarParticipacaoPendente() {
        participacao.setStatus(StatusParticipacao.PENDENTE);
        when(participacaoRepository.findByUsuarioIdAndCaronaId(2L, 10L))
                .thenReturn(Optional.of(participacao));

        assertThrows(RegraDeNegocioException.class,
                () -> service.cancelarParticipacaoPeloPassageiro(10L, 2L, motivo));
    }

    @Test
    void motoristaCancelaPassageiroComMotivoEEnviaNotificacao() {
        when(participacaoRepository.findById(20L)).thenReturn(Optional.of(participacao));

        service.cancelarPassageiroPeloMotorista(10L, 20L, 1L, motivo);

        assertEquals(StatusParticipacao.CANCELADO, participacao.getStatus());
        assertEquals(1, carona.getVagasDisponiveis());
        verify(notificacaoService).notificarCancelamentoPeloMotorista(participacao, "Imprevisto pessoal");
    }

    @Test
    void somenteMotoristaPodeCancelarPassageiro() {
        assertThrows(RegraDeNegocioException.class,
                () -> service.cancelarPassageiroPeloMotorista(10L, 20L, 2L, motivo));
    }

    @Test
    void motoristaCancelaCorridaENotificaParticipantesAtivos() {
        ParticipacaoCarona pendente = criarParticipacao(21L, StatusParticipacao.PENDENTE);
        ParticipacaoCarona recusada = criarParticipacao(22L, StatusParticipacao.REJEITADO);
        when(participacaoRepository.findAllByCaronaIdAndTipo(10L, TipoParticipacao.PASSAGEIRO))
                .thenReturn(List.of(participacao, pendente, recusada));

        service.cancelarCaronaPeloMotorista(10L, 1L);

        assertEquals(StatusCarona.CANCELADA, carona.getStatus());
        assertEquals(StatusParticipacao.CANCELADO, participacao.getStatus());
        assertEquals(StatusParticipacao.CANCELADO, pendente.getStatus());
        assertEquals(StatusParticipacao.REJEITADO, recusada.getStatus());
        verify(notificacaoService).notificarCancelamentoDaCarona(carona, List.of(participacao, pendente));
    }
}
