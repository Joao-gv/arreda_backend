package br.com.arreda.backend.services;

import br.com.arreda.backend.dto.MotoristaCnhStatusDTO;
import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.exception.RecursoNaoEncontradoException;
import br.com.arreda.backend.exception.RegraDeNegocioException;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDate;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * MÃ¡quina de estados da CNH no envio (S8-07): nasce PENDENTE, reenvio
 * apÃ³s rejeiÃ§Ã£o limpa o motivo e a auditoria, arquivo antigo sai.
 */
@ExtendWith(MockitoExtension.class)
class CnhServiceTest {

    private static final byte[] JPEG_1X1 = Base64.getDecoder().decode(
            "/9j/4AAQSkZJRgABAQEAYABgAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/2wBDAQkJCQwLDBgNDRgyIRwhMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjIyMjL/wAARCAABAAEDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwD3+iiigD//2Q==");

    @Mock
    private PerfilMotoristaRepository perfilMotoristaRepository;

    @Mock
    private ArmazenamentoCnh armazenamento;

    private CnhService cnhService;

    @BeforeEach
    void preparar() {
        cnhService = new CnhService(perfilMotoristaRepository, armazenamento);
    }

    private Usuario usuarioComId(Long id) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setEmail("motorista-" + id + "@academico.ifmg.edu.br");
        return usuario;
    }

    private PerfilMotorista perfil(Usuario usuario) {
        PerfilMotorista perfil = new PerfilMotorista();
        perfil.setId(10L);
        perfil.setCnh("01234567890");
        perfil.setValidadeCnh(LocalDate.now().plusYears(3));
        perfil.setUsuario(usuario);
        perfil.setArquivoCnh("cnh/frente.jpg");
        perfil.setArquivoCnhVerso("cnh/verso.jpg");
        return perfil;
    }

    private MockMultipartFile arquivoJpeg(String lado) {
        return new MockMultipartFile("arquivo" + lado, "cnh.jpg", "image/jpeg", JPEG_1X1);
    }

    @Test
    @DisplayName("Envio vÃ¡lido salva o arquivo, define PENDENTE e limpa rejeiÃ§Ã£o anterior")
    void deveSalvarArquivoERedefinirStatus() throws IOException {
        Usuario usuario = usuarioComId(1L);
        PerfilMotorista perfil = perfil(usuario);
        perfil.setStatusCnh(StatusCnh.REJEITADA);
        perfil.setMotivoRejeicao("Documento ilegÃ­vel");
        perfil.setArquivoCnh("cnh/antigo-frente.jpg");
        perfil.setArquivoCnhVerso("cnh/antigo-verso.jpg");
        when(perfilMotoristaRepository.findByUsuarioId(1L)).thenReturn(Optional.of(perfil));
        when(armazenamento.salvar(any(), anyString())).thenReturn("cnh/nova.jpg");
        when(perfilMotoristaRepository.save(perfil)).thenReturn(perfil);

        MotoristaCnhStatusDTO dto = cnhService.enviarCnh(usuario, arquivoJpeg("Frente"), arquivoJpeg("Verso"));

        assertEquals(StatusCnh.PENDENTE, perfil.getStatusCnh());
        assertNull(perfil.getMotivoRejeicao());
        assertNull(perfil.getAvaliadoPor());
        assertNull(perfil.getAvaliadoEm());
        assertEquals("cnh/nova.jpg", perfil.getArquivoCnh());
        assertEquals("cnh/nova.jpg", perfil.getArquivoCnhVerso());
        assertNotNull(dto);
        assertEquals(StatusCnh.PENDENTE, dto.statusCnh());
    }

    @Test
    @DisplayName("UsuÃ¡rio sem perfil de motorista recebe 404")
    void deveRecusarUsuarioSemPerfil() throws IOException {
        when(perfilMotoristaRepository.findByUsuarioId(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> cnhService.enviarCnh(usuarioComId(99L), arquivoJpeg("Frente"), arquivoJpeg("Verso")));
        verify(armazenamento, never()).salvar(any(), anyString());
    }

    @Test
    @DisplayName("Arquivo que nÃ£o Ã© JPEG/PNG real Ã© rejeitado")
    void deveRecusarArquivoQueNaoEhImagem() throws IOException {
        Usuario usuario = usuarioComId(1L);
        when(perfilMotoristaRepository.findByUsuarioId(1L)).thenReturn(Optional.of(perfil(usuario)));
        MockMultipartFile falso = new MockMultipartFile("arquivoFrente", "cnh.jpg",
                "image/jpeg", "isto nao e uma imagem".getBytes());

        assertThrows(RegraDeNegocioException.class, () -> cnhService.enviarCnh(usuario, falso, arquivoJpeg("Verso")));
        verify(armazenamento, never()).salvar(any(), anyString());
    }

    @Test
    @DisplayName("Arquivo maior que 2 MB Ã© rejeitado")
    void deveRecusarArquivoGrande() throws IOException {
        Usuario usuario = usuarioComId(1L);
        when(perfilMotoristaRepository.findByUsuarioId(1L)).thenReturn(Optional.of(perfil(usuario)));
        MockMultipartFile grande = new MockMultipartFile("arquivoFrente", "cnh.jpg",
                "image/jpeg", new byte[2 * 1024 * 1024 + 1]);

        assertThrows(RegraDeNegocioException.class, () -> cnhService.enviarCnh(usuario, grande, arquivoJpeg("Verso")));
        verify(armazenamento, never()).salvar(any(), anyString());
    }

    @Test
    @DisplayName("Arquivo vazio Ã© rejeitado")
    void deveRecusarArquivoVazio() throws IOException {
        Usuario usuario = usuarioComId(1L);
        when(perfilMotoristaRepository.findByUsuarioId(1L)).thenReturn(Optional.of(perfil(usuario)));
        MockMultipartFile vazio = new MockMultipartFile("arquivoFrente", "cnh.jpg",
                "image/jpeg", new byte[0]);

        assertThrows(RegraDeNegocioException.class, () -> cnhService.enviarCnh(usuario, vazio, arquivoJpeg("Verso")));
    }

    @Test
    @DisplayName("Consulta de status devolve status, motivo e validade")
    void deveDevolverStatusAtual() {
        Usuario usuario = usuarioComId(1L);
        PerfilMotorista perfil = perfil(usuario);
        perfil.setStatusCnh(StatusCnh.REJEITADA);
        perfil.setMotivoRejeicao("Dados nÃ£o conferem");
        when(perfilMotoristaRepository.findByUsuarioId(1L)).thenReturn(Optional.of(perfil));

        MotoristaCnhStatusDTO dto = cnhService.obterStatus(usuario);

        assertEquals(StatusCnh.REJEITADA, dto.statusCnh());
        assertEquals("Dados nÃ£o conferem", dto.motivoRejeicao());
        assertEquals(perfil.getValidadeCnh(), dto.validadeCnh());
    }

    @Test
    @DisplayName("Consulta de status sem perfil recebe 404")
    void deveRecusarStatusSemPerfil() {
        when(perfilMotoristaRepository.findByUsuarioId(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> cnhService.obterStatus(usuarioComId(99L)));
    }

    @Test
    @DisplayName("Perfil sem as duas imagens da CNH aparece como NAO_ENVIADA")
    void deveInformarDocumentoNaoEnviado() {
        Usuario usuario = usuarioComId(1L);
        PerfilMotorista perfil = perfil(usuario);
        perfil.setArquivoCnh(null);
        perfil.setArquivoCnhVerso(null);
        perfil.setStatusCnh(StatusCnh.PENDENTE);
        when(perfilMotoristaRepository.findByUsuarioId(1L)).thenReturn(Optional.of(perfil));

        MotoristaCnhStatusDTO dto = cnhService.obterStatus(usuario);

        assertEquals(StatusCnh.NAO_ENVIADA, dto.statusCnh());
        assertNull(dto.motivoRejeicao());
        assertNull(dto.avaliadoEm());
    }
}
