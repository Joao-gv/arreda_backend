package br.com.arreda.backend.models;

import br.com.arreda.backend.enums.PapelUsuario;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "tb_usuarios")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, unique = true)
    private String email;

    @JsonIgnore
    @Column(nullable = false)
    private String senhaHash;

    @Column(nullable = false)
    private String telefone;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name ="email_verificado",nullable = false,
      columnDefinition = "boolean not null default false")
     private boolean emailVerificado = false;

    @Column(name = "foto_key", length = 255)
    private String fotoKey;

    @Column(nullable = false,columnDefinition = "boolean not null default true")
    private boolean ativo = true;

    @Column(name = "anonimizado_em")
    private LocalDateTime anonimizadoEm;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) not null default 'USUARIO'")
    private PapelUsuario papel = PapelUsuario.USUARIO;

    // Relacionamento 1:1 Bidirecional.
    //chave estrangeira (usuario_id) fica na tabela de PerfilMotorista, no atributo 'usuario'.
    @JsonIgnore //Impede que a carona de um loop na hora de adicionar o json
    @OneToOne(mappedBy = "usuario", cascade = CascadeType.ALL)
    @ToString.Exclude
    private PerfilMotorista perfilMotorista;
}
