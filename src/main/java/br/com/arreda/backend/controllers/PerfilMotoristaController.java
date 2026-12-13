package br.com.arreda.backend.controllers;


import br.com.arreda.backend.dto.PerfilMotoristaCreateDTO;
import br.com.arreda.backend.services.PerfilMotoristaService;
import br.com.arreda.backend.dto.MotoristaCnhStatusDTO;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import br.com.arreda.backend.models.Usuario;

@RestController
@RequestMapping("/api/motorista/perfil")
@Tag(name = "Motorista", description = "Endpoints para criar perfil de motorista")
@RequiredArgsConstructor
public class PerfilMotoristaController {
    private final PerfilMotoristaService perfilMotoristaService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> criarPerfil(
            @Valid @ModelAttribute PerfilMotoristaCreateDTO dto,
            @RequestPart("arquivoFrente") MultipartFile frente,
            @RequestPart("arquivoVerso") MultipartFile verso) {
        try{
        //pega o email do usuário autenticado
        var principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        //transforma o usuario em email
        br.com.arreda.backend.models.Usuario usuarioLogado = (br.com.arreda.backend.models.Usuario) principal;
        String emailAutenticado = usuarioLogado.getEmail();
        //passo dto e email para o service
        MotoristaCnhStatusDTO resposta = perfilMotoristaService.criarPerfil(dto, emailAutenticado, frente, verso);
        return ResponseEntity.status(HttpStatus.CREATED).body(resposta);
    } catch (IllegalArgumentException e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        }
    }
}
