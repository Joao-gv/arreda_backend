package br.com.arreda.backend.controllers;

import br.com.arreda.backend.repositories.UsuarioRepository;
import br.com.arreda.backend.services.EmailService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Critérios de aceite da S8-05 na rota real de cadastro: domínio externo
 * rejeitado com 400 e mensagem amigável, e-mail institucional em maiúsculas
 * aceito e gravado em minúsculas, subdomínio parecido rejeitado.
 * O EmailService é mockado; os dados criados são revertidos por @Transactional.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CadastroEmailInstitucionalEndpointTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @MockitoBean
    private EmailService emailService;

    private String emailUnico(String prefixo) {
        return prefixo + "-" + UUID.randomUUID();
    }

    @Test
    void dominioExterno_rejeitadoComMensagemAmigavel() throws Exception {
        mockMvc.perform(post("/api/usuarios/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Teste Dominio\",\"email\":\"" + emailUnico("joao") + "@gmail.com"
                                + "\",\"senha\":\"senha123\",\"telefone\":\"31999990000\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].campo").value("email"))
                .andExpect(jsonPath("$[0].mensagem").value(
                        "Use seu e-mail institucional do IFMG (@ifmg.edu.br ou @academico.ifmg.edu.br)"));
    }

    @Test
    void raEmMaiusculas_aceitoEGravadoEmMinusculas() throws Exception {
        String email = emailUnico("1234567") + "@ACADEMICO.IFMG.EDU.BR";
        mockMvc.perform(post("/api/usuarios/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Teste Dominio\",\"email\":\"" + email
                                + "\",\"senha\":\"senha123\",\"telefone\":\"31999990000\"}"))
                .andExpect(status().isCreated());
        assertNotNull(usuarios.findByEmail(email.toLowerCase()),
                "o e-mail deve ser gravado em minúsculas");
    }

    @Test
    void subdominioParecido_rejeitado() throws Exception {
        mockMvc.perform(post("/api/usuarios/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Teste Dominio\",\"email\":\"" + emailUnico("fulano")
                                + "@ifmg.edu.br.invasor.com"
                                + "\",\"senha\":\"senha123\",\"telefone\":\"31999990000\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].campo").value("email"));
    }

    @Test
    void dominioIfmgDeServidor_aceito() throws Exception {
        mockMvc.perform(post("/api/usuarios/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Teste Dominio\",\"email\":\"" + emailUnico("servidor")
                                + "@ifmg.edu.br"
                                + "\",\"senha\":\"senha123\",\"telefone\":\"31999990000\"}"))
                .andExpect(status().isCreated());
    }
}
