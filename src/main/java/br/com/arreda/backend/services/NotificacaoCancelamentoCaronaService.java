package br.com.arreda.backend.services;

import br.com.arreda.backend.enums.StatusParticipacao;
import br.com.arreda.backend.models.Carona;
import br.com.arreda.backend.models.ParticipacaoCarona;
import br.com.arreda.backend.models.Usuario;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificacaoCancelamentoCaronaService {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoCancelamentoCaronaService.class);

    private static final DateTimeFormatter FORMATO_DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
    private final EmailService emailService;

    public void notificarCancelamentoPeloPassageiro(ParticipacaoCarona participacao, String motivo) {
        Carona carona = participacao.getCarona();
        Usuario motorista = carona.getPerfilMotorista().getUsuario();
        if (!podeReceberEmail(motorista)) return;

        enviar(motorista.getEmail(), "Passageiro cancelou a participação | Arreda",
                "/templates/email-cancelamento-passageiro.html", Map.of(
                        "nomeMotorista", texto(motorista.getNome()),
                        "nomePassageiro", texto(participacao.getUsuario().getNome()),
                        "origem", texto(carona.getOrigem()),
                        "destino", texto(carona.getDestino()),
                        "dataHora", FORMATO_DATA.format(carona.getDataHoraPartida()),
                        "motivo", motivo));
    }

    public void notificarCancelamentoPeloMotorista(ParticipacaoCarona participacao, String motivo) {
        Usuario passageiro = participacao.getUsuario();
        if (!podeReceberEmail(passageiro)) return;

        Carona carona = participacao.getCarona();
        enviar(passageiro.getEmail(), "Sua participação foi cancelada | Arreda",
                "/templates/email-cancelamento-participacao.html", Map.of(
                        "nomePassageiro", texto(passageiro.getNome()),
                        "nomeMotorista", texto(carona.getPerfilMotorista().getUsuario().getNome()),
                        "origem", texto(carona.getOrigem()),
                        "destino", texto(carona.getDestino()),
                        "dataHora", FORMATO_DATA.format(carona.getDataHoraPartida()),
                        "motivo", motivo));
    }

    public void notificarCancelamentoDaCarona(Carona carona, List<ParticipacaoCarona> participacoesAfetadas) {
        for (ParticipacaoCarona participacao : participacoesAfetadas) {
            Usuario passageiro = participacao.getUsuario();
            if (!podeReceberEmail(passageiro)) continue;

            enviar(passageiro.getEmail(), "Carona cancelada pelo motorista | Arreda",
                    "/templates/email-cancelamento-carona.html", Map.of(
                            "nomePassageiro", texto(passageiro.getNome()),
                            "nomeMotorista", texto(carona.getPerfilMotorista().getUsuario().getNome()),
                            "origem", texto(carona.getOrigem()),
                            "destino", texto(carona.getDestino()),
                            "dataHora", FORMATO_DATA.format(carona.getDataHoraPartida())));
        }
    }

    private void enviar(String destinatario, String assunto, String template, Map<String, String> variaveis) {
        try {
            emailService.enviar(destinatario, assunto, TemplateEmail.renderizar(template, variaveis));
        } catch (RuntimeException excecao) {
            log.error("Falha ao preparar notificação de cancelamento com assunto '{}'.", assunto, excecao);
        }
    }

    private boolean podeReceberEmail(Usuario usuario) {
        return usuario != null && usuario.isAtivo() && usuario.getEmail() != null;
    }

    private String texto(String valor) {
        return valor == null ? "" : valor;
    }
}
