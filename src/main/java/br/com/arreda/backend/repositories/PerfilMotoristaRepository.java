package br.com.arreda.backend.repositories;

import br.com.arreda.backend.enums.StatusCnh;
import br.com.arreda.backend.models.PerfilMotorista;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PerfilMotoristaRepository extends JpaRepository<PerfilMotorista, Long> {
    // Herda todas as operações de CRUD básicas (save, findById, delete, etc.)
    Optional<PerfilMotorista> findByUsuarioId(long usuarioId);
    Page<PerfilMotorista> findByStatusCnh(StatusCnh statusCnh, Pageable pageable);
    Page<PerfilMotorista> findByStatusCnhAndArquivoCnhIsNotNullAndArquivoCnhVersoIsNotNull(
            StatusCnh statusCnh, Pageable pageable);
    long countByStatusCnh(StatusCnh statusCnh);
}
