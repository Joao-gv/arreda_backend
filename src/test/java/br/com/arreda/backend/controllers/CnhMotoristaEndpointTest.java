package br.com.arreda.backend.controllers;

import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.models.Veiculo;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import br.com.arreda.backend.repositories.TokenVerificacaoRepository;
import br.com.arreda.backend.repositories.UsuarioRepository;
import br.com.arreda.backend.repositories.VeiculoRepository;
import br.com.arreda.backend.services.EmailService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Critérios de aceite da S8-07 na rota real: envio da CNH nasce PENDENTE,
 * publicar carona com CNH pendente falha com mensagem clara e reenvio
 * após rejeição volta para PENDENTE limpando o motivo.
 * O EmailService é mockado; os dados criados são revertidos por @Transactional.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CnhMotoristaEndpointTest {

    private static final byte[] JPEG_1X1 = Base64.getDecoder().decode(
            "/9j/4AAQSkZJRgABAQEAYABgAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAABAAEDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwD3+iiigD//2Q==");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private PerfilMotoristaRepository perfis;

    @Autowired
    private TokenVerificacaoRepository tokens;

    @Autowired
    private VeiculoRepository veiculos;

    @MockitoBean
    private EmailService emailService;

    private record Sessao(String token, Usuario usuario) {}

    private Sessao cadastrarELogar(String nome) throws Exception {
        String email = nome.toLowerCase() + "-" + UUID.randomUUID() + "@academico.ifmg.edu.br";
        mockMvc.perform(post("/api/usuarios/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"" + nome + "\",\"email\":\"" + email
                                + "\",\"senha\":\"senha123\",\"telefone\":\"31999990000\"}"))
                .andExpect(status().isCreated());

        Usuario usuario = usuarios.findByEmail(email).orElseThrow();
        String tokenConfirmacao = tokens.findAll().stream()
                .filter(t -> t.getUsuario().getId().equals(usuario.getId()))
                .filter(t -> "CONFIRMACAO_EMAIL".equals(t.getTipo().name()))
                .filter(t -> t.getUsadoEm() == null)
                .findFirst().orElseThrow().getToken();
        mockMvc.perform(post("/api/auth/confirmar-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + tokenConfirmacao + "\"}"))
                .andExpect(status().isOk());

        String resposta = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"senha\":\"senha123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = com.jayway.jsonpath.JsonPath.read(resposta, "$.accessToken");
        return new Sessao(accessToken, usuario);
    }

    private void criarPerfil(String token, String cnh) throws Exception {
        mockMvc.perform(multipart("/api/motorista/perfil")
                        .header("Authorization", "Bearer " + token)
                        .param("cnh", cnh)
                        .param("validadeCnh", "2031-12-31")
                        .file(arquivoCnhFrente())
                        .file(arquivoCnhVerso()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statusCnh").value("PENDENTE"));
    }


    private String cnhUnica() {
        return "cnh-" + UUID.randomUUID();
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
    private MockMultipartFile arquivoCnhFrente() {
        return new MockMultipartFile("arquivoFrente", "frente.jpg", "image/jpeg", JPEG_1X1);
    }

    private MockMultipartFile arquivoCnhVerso() {
        return new MockMultipartFile("arquivoVerso", "verso.jpg", "image/jpeg", JPEG_1X1);
    }

    @Test
    @DisplayName("Envio da CNH nasce PENDENTE e o status fica visível")
    void deveEnviarCnhEDevolverStatusPendente() throws Exception {
        Sessao sessao = cadastrarELogar("MotoristaCnh");
        criarPerfil(sessao.token(), cnhUnica());

        mockMvc.perform(get("/api/motoristas/me/cnh")
                        .header("Authorization", "Bearer " + sessao.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCnh").value("PENDENTE"));

        PerfilMotorista perfil = perfis.findByUsuarioId(sessao.usuario().getId()).orElseThrow();
        assertNotNull(perfil.getArquivoCnh(), "a frente da CNH deve ter chave registrada");
        assertNotNull(perfil.getArquivoCnhVerso(), "o verso da CNH deve ter chave registrada");
    }

    @Test
    @DisplayName("Publicar carona com CNH PENDENTE falha com mensagem clara")
    void deveBloquearPublicacaoComCnhPendente() throws Exception {
        Sessao sessao = cadastrarELogar("BloqueadoCnh");
        criarPerfil(sessao.token(), cnhUnica());
        mockMvc.perform(post("/api/motorista/veiculos")
                        .header("Authorization", "Bearer " + sessao.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"placa\":\"" + placaUnica()
                                + "\",\"marca\":\"VW\",\"modelo\":\"Gol\",\"cor\":\"Prata\",\"capacidadePassageiros\":4}"))
                .andExpect(status().isCreated());

        mockMvc.perform(multipart("/api/motoristas/me/cnh")
                        .file(arquivoCnhFrente())
                        .file(arquivoCnhVerso())
                        .header("Authorization", "Bearer " + sessao.token()))
                .andExpect(status().isOk());

        Long veiculoId = veiculos.findAll().stream()
                .filter(v -> v.getPerfilMotorista().getUsuario().getId().equals(sessao.usuario().getId()))
                .findFirst().orElseThrow().getId();

        mockMvc.perform(post("/api/caronas/publicar")
                        .header("Authorization", "Bearer " + sessao.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origem\":\"IFMG\",\"destino\":\"Contagem\",\"datahoraPartida\":\"2030-01-10T08:00:00\",\"valorSugerido\":10.0,\"vagas\":2,\"veiculoId\":"
                                + veiculoId + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value(
                        org.hamcrest.Matchers.containsString("CNH")));
    }

    @Test
    @DisplayName("Reenvio após rejeição volta para PENDENTE e limpa o motivo")
    void deveLimparMotivoAoReenviar() throws Exception {
        Sessao sessao = cadastrarELogar("ReenvioCnh");
        criarPerfil(sessao.token(), cnhUnica());
        mockMvc.perform(multipart("/api/motoristas/me/cnh")
                        .file(arquivoCnhFrente())
                        .file(arquivoCnhVerso())
                        .header("Authorization", "Bearer " + sessao.token()))
                .andExpect(status().isOk());

        // Simula a rejeição da coordenação (moderação detalhada é a S8-08)
        PerfilMotorista perfil = perfis.findByUsuarioId(sessao.usuario().getId()).orElseThrow();
        String chaveAntiga = perfil.getArquivoCnh();
        perfil.setStatusCnh(StatusCnh.REJEITADA);
        perfil.setMotivoRejeicao("Documento ilegível");
        perfis.save(perfil);

        mockMvc.perform(multipart("/api/motoristas/me/cnh")
                        .file(arquivoCnhFrente())
                        .file(arquivoCnhVerso())
                        .header("Authorization", "Bearer " + sessao.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCnh").value("PENDENTE"));

        mockMvc.perform(get("/api/motoristas/me/cnh")
                        .header("Authorization", "Bearer " + sessao.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statusCnh").value("PENDENTE"))
                .andExpect(jsonPath("$.motivoRejeicao").doesNotExist());

        assertNotEquals(chaveAntiga, perfis.findByUsuarioId(sessao.usuario().getId()).orElseThrow().getArquivoCnh(),
                "o reenvio deve trocar o arquivo antigo");
    }

    @Test
    @DisplayName("Consulta de status sem perfil de motorista recebe 404")
    void deveRecusarStatusSemPerfil() throws Exception {
        Sessao sessao = cadastrarELogar("PassageiroCnh");

        mockMvc.perform(get("/api/motoristas/me/cnh")
                        .header("Authorization", "Bearer " + sessao.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Cadastro de motorista sem os dois lados da CNH não cria perfil")
    void deveExigirAsDuasImagensNoCadastro() throws Exception {
        Sessao sessao = cadastrarELogar("CadastroSemCnhCompleta");
        mockMvc.perform(multipart("/api/motorista/perfil")
                        .header("Authorization", "Bearer " + sessao.token())
                        .param("cnh", cnhUnica())
                        .param("validadeCnh", "2031-12-31")
                        .file(arquivoCnhFrente()))
                .andExpect(status().isBadRequest());

        org.junit.jupiter.api.Assertions.assertTrue(
                perfis.findByUsuarioId(sessao.usuario().getId()).isEmpty());
    }
}
