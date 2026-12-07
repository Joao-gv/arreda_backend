package br.com.arreda.backend.repositories;

import br.com.arreda.backend.enums.PapelUsuario;
import br.com.arreda.backend.models.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /**
     * Verifica se já existe um usuário cadastrado com o e-mail informado.
     * Mapeado automaticamente pelo Spring Data JPA.
     *
     * @param email E-mail acadêmico a ser verificado
     * @return true se o e-mail já estiver em uso, false caso contrário
     */
    boolean existsByEmail(String email);
    Optional<Usuario> findByEmail(String email);
    @Query("""
        SELECT u FROM Usuario u
        WHERE (LOWER(u.nome) LIKE LOWER(CONCAT('%', :busca, '%'))
               OR LOWER(u.email) LIKE LOWER(CONCAT('%', :busca, '%')))
          AND (:papel IS NULL OR u.papel = :papel)
        """)
    Page<Usuario> buscarParaAdmin(@Param("busca") String busca,
                                  @Param ("papel") PapelUsuario papel,
                                  Pageable pageable);
}