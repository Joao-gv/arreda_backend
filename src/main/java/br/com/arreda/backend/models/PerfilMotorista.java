package br.com.arreda.backend.models;

import br.com.arreda.backend.enums.StatusCnh;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tb_perfil_motorista")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PerfilMotorista {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String cnh;

    @Column(name = "validade_cnh", nullable = false)
    private LocalDate validadeCnh;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_cnh", nullable = false, length = 20)
    private StatusCnh statusCnh = StatusCnh.PENDENTE;

    @Column(name = "motivo_rejeicao")
    private String motivoRejeicao;

    @Column(name = "arquivo_cnh", length = 255)
    private String arquivoCnh;

    @Column(name = "arquivo_cnh_verso", length = 255)
    private String arquivoCnhVerso;

    @ManyToOne
    @JoinColumn(name = "avaliado_por")
    @ToString.Exclude
    private Usuario avaliadoPor;

    @Column(name = "avaliado_em")
    private LocalDateTime avaliadoEm;

    // Relacionamento 1:1 onde ESTA tabela é a dona da chave estrangeira
    @OneToOne
    @JoinColumn(name = "usuario_id", referencedColumnName = "id")
    @ToString.Exclude
    private Usuario usuario;
    @OneToMany(mappedBy = "perfilMotorista", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Veiculo> veiculos = new ArrayList<>();
}
