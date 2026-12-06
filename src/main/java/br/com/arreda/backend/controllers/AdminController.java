package br.com.arreda.backend.controllers;

import br.com.arreda.backend.dto.PaginaDTO;
import br.com.arreda.backend.dto.admin.AdminMetricasDTO;
import br.com.arreda.backend.dto.admin.AdminMotoristaPendenteDTO;
import br.com.arreda.backend.dto.admin.AdminUsuarioDTO;
import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.services.AdminService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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
}