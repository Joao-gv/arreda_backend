package br.com.arreda.backend.services;

import br.com.arreda.backend.enums.StatusParticipacao;
import br.com.arreda.backend.enums.TipoParticipacao;
import br.com.arreda.backend.models.Carona;
import br.com.arreda.backend.models.ParticipacaoCarona;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificacaoCancelamentoCaronaServiceTest {

    @Mock private EmailService emailService;

    private NotificacaoCancelamentoCaronaService service;
    private Carona carona;
    private Usuario motorista;
    private Usuario passageiro;

    @BeforeEach
    void preparar() {
        service = new NotificacaoCancelamentoCaronaService(emailService);
        motorista = usuario(1L, "Motorista", "motorista@ifmg.edu.br");
        passageiro = usuario(2L, "Passageiro", "passageiro@ifmg.edu.br");
        PerfilMotorista perfil = new PerfilMotorista();
        perfil.setUsuario(motorista);
        carona = new Carona();
        carona.setOrigem("Campus");
        carona.setDestino("Centro");
        carona.setDataHoraPartida(LocalDateTime.of(2027, 1, 10, 8, 30));
        carona.setPerfilMotorista(perfil);
    }

    @Test
    void emailAoMotoristaContemMotivoEscapado() {
        ParticipacaoCarona participacao = participacao(10L, StatusParticipacao.CONFIRMADO);

        service.notificarCancelamentoPeloPassageiro(participacao, "Não posso <hoje> & amanhã");

        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(eq("motorista@ifmg.edu.br"),
                eq("Passageiro cancelou a participação | Arreda"), corpo.capture());
        assertTrue(corpo.getValue().contains("Não posso &lt;hoje&gt; &amp; amanhã"));
        assertTrue(corpo.getValue().contains("Campus → Centro"));
    }

    @Test
    void emailAoPassageiroAfetadoContemMotivoDoMotorista() {
        ParticipacaoCarona participacao = participacao(10L, StatusParticipacao.CONFIRMADO);

        service.notificarCancelamentoPeloMotorista(participacao, "Mudança de planos");

        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(eq("passageiro@ifmg.edu.br"),
                eq("Sua participação foi cancelada | Arreda"), corpo.capture());
        assertTrue(corpo.getValue().contains("Mudança de planos"));
        assertTrue(corpo.getValue().contains("Motorista"));
    }

    @Test
    void cancelamentoGeralNotificaTodosOsPassageirosAfetados() {
        Usuario segundoPassageiro = usuario(3L, "Segundo", "segundo@ifmg.edu.br");
        ParticipacaoCarona primeira = participacao(10L, StatusParticipacao.CONFIRMADO);
        ParticipacaoCarona segunda = participacao(11L, StatusParticipacao.PENDENTE);
        segunda.setUsuario(segundoPassageiro);

        service.notificarCancelamentoDaCarona(carona, List.of(primeira, segunda));

        verify(emailService, times(1)).enviar(eq("passageiro@ifmg.edu.br"),
                eq("Carona cancelada pelo motorista | Arreda"), org.mockito.ArgumentMatchers.anyString());
        verify(emailService, times(1)).enviar(eq("segundo@ifmg.edu.br"),
                eq("Carona cancelada pelo motorista | Arreda"), org.mockito.ArgumentMatchers.anyString());
    }

    private ParticipacaoCarona participacao(Long id, StatusParticipacao status) {
        ParticipacaoCarona participacao = new ParticipacaoCarona();
        participacao.setId(id);
        participacao.setCarona(carona);
        participacao.setUsuario(passageiro);
        participacao.setTipo(TipoParticipacao.PASSAGEIRO);
        participacao.setStatus(status);
        return participacao;
    }

    private Usuario usuario(Long id, String nome, String email) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNome(nome);
        usuario.setEmail(email);
        usuario.setAtivo(true);
        return usuario;
    }
}
