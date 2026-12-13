package br.com.arreda.backend.controllers;

import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import br.com.arreda.backend.repositories.TokenVerificacaoRepository;
import br.com.arreda.backend.repositories.UsuarioRepository;
import br.com.arreda.backend.repositories.VeiculoRepository;
import br.com.arreda.backend.services.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Critérios de aceite da S8-08 na rota real: moderação exclusiva de admin,
 * aprovação libera publicação imediatamente, rejeição exige motivo, e-mail
 * nos dois casos e auditoria no banco.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminCnhEndpointTest {

    private static final byte[] JPEG_1X1 = Base64.getDecoder().decode(
            "/9j/4AAQSkZJRgABAQEAYABgAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAABAAEDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwD3+iiigD//2Q==");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private PerfilMotoristaRepository perfis;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenVerificacaoRepository tokens;

    @Autowired
    private VeiculoRepository veiculos;

    @MockitoBean
    private EmailService emailService;

    private String tokenAdmin;
    private Usuario admin;
    private String tokenMotorista;
    private Long perfilMotoristaId;

    @BeforeEach
    void prepararAdmin() throws Exception {
        String emailAdmin = "coordenacao-" + UUID.randomUUID() + "@ifmg.edu.br";
        admin = new Usuario();
        admin.setNome("Coordenação Teste");
        admin.setEmail(emailAdmin);
        admin.setSenhaHash(passwordEncoder.encode("senha123"));
        admin.setTelefone("31999990001");
        admin.setEmailVerificado(true);
        admin.setPapel(br.com.arreda.backend.enums.PapelUsuario.ADMIN);
        usuarios.save(admin);
        tokenAdmin = logar(emailAdmin);
    }

    private String logar(String email) throws Exception {
        String resposta = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"senha\":\"senha123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(resposta, "$.accessToken");
    }

    private void confirmarEmail(Usuario usuario) throws Exception {
        String tokenConfirmacao = tokens.findAll().stream()
                .filter(t -> t.getUsuario().getId().equals(usuario.getId()))
                .filter(t -> "CONFIRMACAO_EMAIL".equals(t.getTipo().name()))
                .filter(t -> t.getUsadoEm() == null)
                .findFirst().orElseThrow().getToken();
        mockMvc.perform(post("/api/auth/confirmar-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + tokenConfirmacao + "\"}"))
                .andExpect(status().isOk());
    }

    private String placaUnica() {
        String letras = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        int semente = UUID.randomUUID().hashCode();
        return "" + letras.charAt(Math.abs(semente) % 26)
                + letras.charAt(Math.abs(semente / 7) % 26)
                + letras.charAt(Math.abs(semente / 13) % 26)
                + Math.abs(semente / 31) % 10
                + letras.charAt(Math.abs(semente / 53) % 26)
                + String.format("%02d", Math.abs(semente / 97) % 100);
    }

    /** Cria motorista com perfil, veículo e CNH enviada; devolve o token dele. */
    private void criarMotoristaComCnh() throws Exception {
        String email = "motorista-" + UUID.randomUUID() + "@academico.ifmg.edu.br";
        mockMvc.perform(post("/api/usuarios/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Motorista Moderado\",\"email\":\"" + email
                                + "\",\"senha\":\"senha123\",\"telefone\":\"31999990002\"}"))
                .andExpect(status().isCreated());
        Usuario motorista = usuarios.findByEmail(email).orElseThrow();

        // confirma o e-mail para liberar o login (S7-03)
        confirmarEmail(motorista);

        String token = logar(email);

        String cnh = "cnh-" + UUID.randomUUID();
        MockMultipartFile arquivoFrente = new MockMultipartFile("arquivoFrente", "frente.jpg",
                "image/jpeg", JPEG_1X1);
        MockMultipartFile arquivoVerso = new MockMultipartFile("arquivoVerso", "verso.jpg",
                "image/jpeg", JPEG_1X1);
        mockMvc.perform(multipart("/api/motorista/perfil")
                        .header("Authorization", "Bearer " + token)
                        .param("cnh", cnh)
                        .param("validadeCnh", "2031-12-31")
                        .file(arquivoFrente)
                        .file(arquivoVerso))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCnh").value("PENDENTE"));

        perfilMotoristaId = perfis.findByUsuarioId(motorista.getId()).orElseThrow().getId();

        tokenMotorista = token;
    }

    @Test
    @DisplayName("Usuário comum não acessa a moderação da CNH (403)")
    void usuarioComumRecebe403() throws Exception {
        criarMotoristaComCnh();

        mockMvc.perform(post("/api/admin/cnh/" + perfilMotoristaId + "/aprovar")
                        .header("Authorization", "Bearer " + tokenMotorista)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"validadeCnh\":\"2031-12-31\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/cnh/" + perfilMotoristaId + "/arquivo")
                        .header("Authorization", "Bearer " + tokenMotorista))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin aprova a CNH: auditoria registrada e motorista publica carona imediatamente")
    void adminAprovaEMotoristaPublica() throws Exception {
        criarMotoristaComCnh();

        mockMvc.perform(post("/api/admin/cnh/" + perfilMotoristaId + "/aprovar")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"validadeCnh\":\"2032-06-30\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCnh").value("APROVADA"));

        PerfilMotorista perfil = perfis.findById(perfilMotoristaId).orElseThrow();
        assertEquals(StatusCnh.APROVADA, perfil.getStatusCnh());
        assertEquals(admin.getId(), perfil.getAvaliadoPor().getId());
        assertNotNull(perfil.getAvaliadoEm());

        String placa = placaUnica();
        mockMvc.perform(post("/api/motorista/veiculos")
                        .header("Authorization", "Bearer " + tokenMotorista)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placa\":\"" + placa
                                + "\",\"marca\":\"VW\",\"modelo\":\"Gol\",\"cor\":\"Prata\",\"capacidadePassageiros\":4}"))
                .andExpect(status().isCreated());

        Long veiculoId = veiculos.findAll().stream()
                .filter(v -> v.getPerfilMotorista().getId().equals(perfilMotoristaId))
                .findFirst().orElseThrow().getId();

        mockMvc.perform(post("/api/caronas/publicar")
                        .header("Authorization", "Bearer " + tokenMotorista)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origem\":\"IFMG\",\"destino\":\"Contagem\",\"datahoraPartida\":\"2030-01-10T08:00:00\",\"valorSugerido\":10.0,\"vagas\":2,\"veiculoId\":"
                                + veiculoId + "}"))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Rejeitar sem motivo retorna 400")
    void rejeitarSemMotivoRecebe400() throws Exception {
        criarMotoristaComCnh();

        mockMvc.perform(post("/api/admin/cnh/" + perfilMotoristaId + "/rejeitar")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Rejeitar com motivo muda o status e dispara e-mail com o motivo")
    void rejeitarComMotivoMudaStatusEEnviaEmail() throws Exception {
        criarMotoristaComCnh();

        mockMvc.perform(post("/api/admin/cnh/" + perfilMotoristaId + "/rejeitar")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Documento ilegível\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCnh").value("REJEITADA"))
                .andExpect(jsonPath("$.motivoRejeicao").value("Documento ilegível"));

        PerfilMotorista perfil = perfis.findById(perfilMotoristaId).orElseThrow();
        assertEquals(StatusCnh.REJEITADA, perfil.getStatusCnh());
        assertEquals(admin.getId(), perfil.getAvaliadoPor().getId());

        verify(emailService, times(1)).enviar(contains("@"), contains("rejeitada"), contains("Documento ilegível"));
    }

    @Test
    @DisplayName("Não é possível aprovar CNH com validade vencida")
    void aprovarValidadeVencidaRecebe400() throws Exception {
        criarMotoristaComCnh();

        mockMvc.perform(post("/api/admin/cnh/" + perfilMotoristaId + "/aprovar")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"validadeCnh\":\"2020-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$[0].mensagem").value(
                        "Não é possível aprovar uma CNH com validade vencida."));
    }

    @Test
    @DisplayName("Admin baixa o arquivo da CNH; sem arquivo recebe 404")
    void adminBaixaArquivoDaCnh() throws Exception {
        criarMotoristaComCnh();

        mockMvc.perform(get("/api/admin/cnh/" + perfilMotoristaId + "/arquivo")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/cnh/" + perfilMotoristaId + "/arquivo/verso")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk());

        // perfil sem arquivo
        PerfilMotorista perfil = perfis.findById(perfilMotoristaId).orElseThrow();
        perfil.setArquivoCnh(null);

        mockMvc.perform(get("/api/admin/cnh/" + perfilMotoristaId + "/arquivo")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Aprovar perfil sem os dois documentos retorna 400")
    void aprovarSemArquivoRecebe400() throws Exception {
        String email = "motorista-sem-arquivo-" + UUID.randomUUID() + "@academico.ifmg.edu.br";
        mockMvc.perform(post("/api/usuarios/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Motorista SemArquivo\",\"email\":\"" + email
                                + "\",\"senha\":\"senha123\",\"telefone\":\"31999990003\"}"))
                .andExpect(status().isCreated());
        Usuario motoristaSemArquivo = usuarios.findByEmail(email).orElseThrow();
        confirmarEmail(motoristaSemArquivo);
        String token = logar(email);

        PerfilMotorista perfilIncompleto = new PerfilMotorista();
        perfilIncompleto.setCnh("cnh-" + UUID.randomUUID());
        perfilIncompleto.setValidadeCnh(LocalDate.of(2031, 12, 31));
        perfilIncompleto.setUsuario(motoristaSemArquivo);
        perfilIncompleto.setStatusCnh(StatusCnh.PENDENTE);
        Long perfilId = perfis.save(perfilIncompleto).getId();

        mockMvc.perform(post("/api/admin/cnh/" + perfilId + "/aprovar")
                        .header("Authorization", "Bearer " + tokenAdmin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"validadeCnh\":\"2032-06-30\"}"))
                .andExpect(status().isBadRequest());
    }
}
