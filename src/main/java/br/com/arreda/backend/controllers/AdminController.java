package br.com.arreda.backend.controllers;

import br.com.arreda.backend.dto.MotoristaCnhStatusDTO;
import br.com.arreda.backend.dto.PaginaDTO;
import br.com.arreda.backend.dto.admin.AdminMetricasDTO;
import br.com.arreda.backend.dto.admin.AdminMotoristaPendenteDTO;
import br.com.arreda.backend.dto.admin.AdminUsuarioDTO;
import br.com.arreda.backend.dto.admin.AprovarCnhDTO;
import br.com.arreda.backend.dto.admin.RejeitarCnhDTO;
import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.models.Usuario;
import br.com.arreda.backend.services.AdminService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Endpoints do painel administrativo")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/status")
    public ResponseEntity<Map<String, String>> status() {
        return ResponseEntity.ok(Map.of("status", "Acesso de administrador confirmado."));
    }

    @GetMapping("/usuarios")
    public ResponseEntity<PaginaDTO<AdminUsuarioDTO>> listarUsuarios(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) PapelUsuario papel,
            @PageableDefault(size = 20, sort = "nome", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(adminService.listarUsuarios(busca, papel, pageable));
    }

    @GetMapping("/motoristas/pendentes")
    public ResponseEntity<PaginaDTO<AdminMotoristaPendenteDTO>> listarMotoristasPendentes(
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(adminService.listarMotoristasPendentes(pageable));
    }

    @GetMapping("/metricas")
    public ResponseEntity<AdminMetricasDTO> obterMetricas() {
        return ResponseEntity.ok(adminService.obterMetricas());
    }

    @PostMapping("/cnh/{perfilMotoristaId}/aprovar")
    public ResponseEntity<MotoristaCnhStatusDTO> aprovarCnh(
            @PathVariable Long perfilMotoristaId,
            @Valid @RequestBody AprovarCnhDTO dto,
            @AuthenticationPrincipal Usuario admin) {
        return ResponseEntity.ok(adminService.aprovarCnh(perfilMotoristaId, dto, admin));
    }

    @PostMapping("/cnh/{perfilMotoristaId}/rejeitar")
    public ResponseEntity<MotoristaCnhStatusDTO> rejeitarCnh(
            @PathVariable Long perfilMotoristaId,
            @Valid @RequestBody RejeitarCnhDTO dto,
            @AuthenticationPrincipal Usuario admin) {
        return ResponseEntity.ok(adminService.rejeitarCnh(perfilMotoristaId, dto, admin));
    }

    @GetMapping("/cnh/{perfilMotoristaId}/arquivo")
    public ResponseEntity<byte[]> baixarArquivoCnh(@PathVariable Long perfilMotoristaId) {
        return baixarArquivoCnh(perfilMotoristaId, "frente");
    }

    @GetMapping("/cnh/{perfilMotoristaId}/arquivo/{lado}")
    public ResponseEntity<byte[]> baixarArquivoCnh(@PathVariable Long perfilMotoristaId,
                                                   @PathVariable String lado) {
        var arquivo = adminService.buscarArquivoCnh(perfilMotoristaId, lado);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(arquivo.contentType()))
                .body(arquivo.conteudo());
    }
}
