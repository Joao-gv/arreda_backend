package br.com.arreda.backend.services;

import br.com.arreda.backend.dto.MotoristaCnhStatusDTO;
import br.com.arreda.backend.dto.admin.AprovarCnhDTO;
import br.com.arreda.backend.dto.admin.RejeitarCnhDTO;
import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.exception.RecursoNaoEncontradoException;
import br.com.arreda.backend.exception.RegraDeNegocioException;
import br.com.arreda.backend.models.PerfilMotorista;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.CaronaRepository;
import br.com.arreda.backend.repositories.PerfilMotoristaRepository;
import br.com.arreda.backend.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Moderação da CNH (S8-08): aprovar/rejeitar com auditoria, e-mail nos dois
 * casos e arquivo acessível somente pela coordenação.
 */
@ExtendWith(MockitoExtension.class)
class AdminCnhModeracaoTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PerfilMotoristaRepository perfilMotoristaRepository;

    @Mock
    private CaronaRepository caronaRepository;

    @Mock
    private EmailService emailService;

    @Mock
    private ArmazenamentoCnh armazenamentoCnh;

    private AdminService adminService;

    private Usuario admin;
    private Usuario motorista;
    private PerfilMotorista perfil;

    @BeforeEach
    void preparar() {
        adminService = new AdminService(usuarioRepository, perfilMotoristaRepository,
                caronaRepository, emailService, armazenamentoCnh);

        admin = new Usuario();
        admin.setId(1L);
        admin.setNome("Coordenação");
        admin.setEmail("coordenacao@ifmg.edu.br");
        admin.setPapel(PapelUsuario.ADMIN);

        motorista = new Usuario();
        motorista.setId(2L);
        motorista.setNome("Motorista Teste");
        motorista.setEmail("motorista@academico.ifmg.edu.br");
        motorista.setAtivo(true);

        perfil = new PerfilMotorista();
        perfil.setId(10L);
        perfil.setCnh("01234567890");
        perfil.setValidadeCnh(LocalDate.now().plusYears(3));
        perfil.setUsuario(motorista);
        perfil.setStatusCnh(StatusCnh.PENDENTE);
        perfil.setArquivoCnh("cnh/documento.jpg");
        perfil.setArquivoCnhVerso("cnh/documento-verso.jpg");

        lenient().when(perfilMotoristaRepository.findById(10L)).thenReturn(Optional.of(perfil));
        lenient().when(perfilMotoristaRepository.save(perfil)).thenAnswer(invocacao -> invocacao.getArgument(0));
    }

    private AprovarCnhDTO aprovacaoValida() {
        return new AprovarCnhDTO(LocalDate.now().plusYears(2));
    }

    @Test
    @DisplayName("Aprovar define APROVADA, limpa o motivo e registra auditoria")
    void deveAprovarComAuditoria() {
        perfil.setStatusCnh(StatusCnh.REJEITADA);
        perfil.setMotivoRejeicao("Documento ilegível");

        MotoristaCnhStatusDTO dto = adminService.aprovarCnh(10L, aprovacaoValida(), admin);

        assertEquals(StatusCnh.APROVADA, perfil.getStatusCnh());
        assertNull(perfil.getMotivoRejeicao());
        assertEquals(admin, perfil.getAvaliadoPor());
        assertNotNull(perfil.getAvaliadoEm());
        assertEquals(aprovacaoValida().validadeCnh(), perfil.getValidadeCnh());
        assertEquals(StatusCnh.APROVADA, dto.statusCnh());
    }

    @Test
    @DisplayName("Aprovar sem documento enviado é recusado")
    void deveRecusarAprovacaoSemArquivo() {
        perfil.setArquivoCnh(null);
        perfil.setArquivoCnhVerso(null);

        assertThrows(RegraDeNegocioException.class,
                () -> adminService.aprovarCnh(10L, aprovacaoValida(), admin));
        assertEquals(StatusCnh.PENDENTE, perfil.getStatusCnh());
    }

    @Test
    @DisplayName("Aprovação envia e-mail ao motorista")
    void deveEnviarEmailNaAprovacao() {
        adminService.aprovarCnh(10L, aprovacaoValida(), admin);

        ArgumentCaptor<String> destinatario = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> assunto = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(destinatario.capture(), assunto.capture(), corpo.capture());
        assertEquals("motorista@academico.ifmg.edu.br", destinatario.getValue());
        assertTrue(assunto.getValue().contains("aprovada"));
        assertTrue(corpo.getValue().contains("Motorista Teste"));
    }

    @Test
    @DisplayName("Motorista inativo ou anonimizado não recebe e-mail")
    void naoDeveEnviarEmailParaMotoristaInativo() {
        motorista.setAtivo(false);

        adminService.aprovarCnh(10L, aprovacaoValida(), admin);

        verify(emailService, never()).enviar(ArgumentCaptor.forClass(String.class).capture(),
                ArgumentCaptor.forClass(String.class).capture(),
                ArgumentCaptor.forClass(String.class).capture());
    }

    @Test
    @DisplayName("Rejeitar define REJEITADA com motivo e auditoria, e envia e-mail com o motivo")
    void deveRejeitarComMotivoEEnviarEmail() {
        MotoristaCnhStatusDTO dto = adminService.rejeitarCnh(10L,
                new RejeitarCnhDTO("Dados não conferem com o documento."), admin);

        assertEquals(StatusCnh.REJEITADA, perfil.getStatusCnh());
        assertEquals("Dados não conferem com o documento.", perfil.getMotivoRejeicao());
        assertEquals(admin, perfil.getAvaliadoPor());
        assertNotNull(perfil.getAvaliadoEm());
        assertEquals(StatusCnh.REJEITADA, dto.statusCnh());

        ArgumentCaptor<String> assunto = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> corpo = ArgumentCaptor.forClass(String.class);
        verify(emailService).enviar(ArgumentCaptor.forClass(String.class).capture(),
                assunto.capture(), corpo.capture());
        assertTrue(assunto.getValue().contains("rejeitada"));
        assertTrue(corpo.getValue().contains("Dados não conferem com o documento."));
    }

    @Test
    @DisplayName("Arquivo da CNH sai com o content type correto")
    void deveServirArquivoComContentType() throws java.io.IOException {
        when(armazenamentoCnh.ler("cnh/documento.jpg")).thenReturn(new byte[]{1, 2, 3});

        var arquivo = adminService.buscarArquivoCnh(10L);

        assertEquals("image/jpeg", arquivo.contentType());
        assertEquals(3, arquivo.conteudo().length);
    }

    @Test
    @DisplayName("Arquivo inexistente recebe 404")
    void deveRecusarArquivoInexistente() {
        perfil.setArquivoCnh(null);
        perfil.setArquivoCnhVerso(null);

        assertThrows(RecursoNaoEncontradoException.class,
                () -> adminService.buscarArquivoCnh(10L));
    }

    @Test
    @DisplayName("Perfil inexistente na moderação recebe 404")
    void deveRecusarPerfilInexistente() {
        when(perfilMotoristaRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class,
                () -> adminService.aprovarCnh(999L, aprovacaoValida(), admin));
        assertThrows(RecursoNaoEncontradoException.class,
                () -> adminService.buscarArquivoCnh(999L));
    }
}
