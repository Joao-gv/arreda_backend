package br.com.arreda.backend.security;

import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.repositories.UsuarioRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SecurityFilterTest {

    @Mock
    private TokenService tokenService;

    @Mock
    private UsuarioRepository repository;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private SecurityFilter securityFilter;

    @AfterEach
    void limparContexto() {
        // O SecurityContext é global na thread: limpa para um teste não afetar o outro
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Usuário ADMIN recebe a permissão ROLE_ADMIN")
    void deveAtribuirRoleAdmin() throws Exception {
        // Preparar
        Usuario admin = criarUsuario("admin@ifmg.edu.br", PapelUsuario.ADMIN);
        MockHttpServletRequest request = requisicaoComToken("token-admin");
        when(tokenService.validarToken("token-admin")).thenReturn(admin.getEmail());
        when(repository.findByEmail(admin.getEmail())).thenReturn(Optional.of(admin));

        // Executar
        securityFilter.doFilter(request, new MockHttpServletResponse(), filterChain);

        // Verificar
        assertEquals(List.of("ROLE_ADMIN"), permissoesDoContexto());
        verify(filterChain).doFilter(any(), any());
    }

    @Test
    @DisplayName("Usuário comum recebe a permissão ROLE_USUARIO")
    void deveAtribuirRoleUsuario() throws Exception {
        // Preparar
        Usuario comum = criarUsuario("aluno@ifmg.edu.br", PapelUsuario.USUARIO);
        MockHttpServletRequest request = requisicaoComToken("token-comum");
        when(tokenService.validarToken("token-comum")).thenReturn(comum.getEmail());
        when(repository.findByEmail(comum.getEmail())).thenReturn(Optional.of(comum));

        // Executar
        securityFilter.doFilter(request, new MockHttpServletResponse(), filterChain);

        // Verificar
        assertEquals(List.of("ROLE_USUARIO"), permissoesDoContexto());
        verify(filterChain).doFilter(any(), any());
    }

    @Test
    @DisplayName("Requisição sem token segue sem autenticação")
    void naoDeveAutenticarSemToken() throws Exception {
        // Executar
        securityFilter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), filterChain);

        // Verificar
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(tokenService, repository);
        verify(filterChain).doFilter(any(), any());
    }

    private Usuario criarUsuario(String email, PapelUsuario papel) {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("Teste");
        usuario.setEmail(email);
        usuario.setPapel(papel);
        return usuario;
    }

    private MockHttpServletRequest requisicaoComToken(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        return request;
    }

    private List<String> permissoesDoContexto() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(autenticacao, "O usuário deveria estar autenticado");
        return autenticacao.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }
}
