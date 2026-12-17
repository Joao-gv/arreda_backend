package br.com.arreda.backend.config;

import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.repositories.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


@Slf4j
@Component
@RequiredArgsConstructor
public class AdminSeeder implements ApplicationRunner{
    private final UsuarioRepository usuarioRepository;
    @Value("${arreda.admin.email:}")
    private String adminEmail;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if(adminEmail == null || adminEmail.isBlank()){
            log.info("ADMIN_EMAIL não definido; nenhum administrador promovido");
            return;
        }
        usuarioRepository.findByEmail(adminEmail.trim()).ifPresentOrElse(usuario -> {
            if(usuario.getPapel() != PapelUsuario.ADMIN){
                usuario.setPapel(PapelUsuario.ADMIN);
                usuarioRepository.save(usuario);
                log.info("Usuário {} promovido a ADMIN", usuario.getId());
            }
        }, () -> log.warn("ADMIN_EMAIL informado, mas nenhum usuário cadastrado com esse e-mail."));
    }

}
