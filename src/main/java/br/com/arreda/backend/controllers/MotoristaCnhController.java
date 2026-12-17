package br.com.arreda.backend.controllers;

import br.com.arreda.backend.dto.MotoristaCnhStatusDTO;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.services.CnhService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/motoristas")
@Tag(name = "CNH do motorista", description = "Envio e acompanhamento da CNH (S8-07)")
@RequiredArgsConstructor
public class MotoristaCnhController {

    private final CnhService cnhService;

    @Operation(summary = "Envia (ou reenvia) a CNH do motorista logado",
            description = "Aceita JPEG ou PNG de até 2 MB. Cada envio devolve o status para PENDENTE, "
                    + "limpa rejeições anteriores e substitui o arquivo antigo.")
    @PostMapping(value = "/me/cnh", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MotoristaCnhStatusDTO> enviarCnh(
            @AuthenticationPrincipal Usuario usuarioLogado,
            @RequestPart("arquivoFrente") MultipartFile frente,
            @RequestPart("arquivoVerso") MultipartFile verso) {
        return ResponseEntity.ok(cnhService.enviarCnh(usuarioLogado, frente, verso));
    }

    @Operation(summary = "Status da CNH do motorista logado",
            description = "Devolve o status atual (PENDENTE, APROVADA ou REJEITADA) e o motivo da rejeição, se houver.")
    @GetMapping("/me/cnh")
    public ResponseEntity<MotoristaCnhStatusDTO> obterStatus(
            @AuthenticationPrincipal Usuario usuarioLogado) {
        return ResponseEntity.ok(cnhService.obterStatus(usuarioLogado));
    }
}
