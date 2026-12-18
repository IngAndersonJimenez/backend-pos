package com.codevision.pos.domain.repository.organizacion;

import com.codevision.pos.domain.entity.organizacion.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA para la entidad {{ @link Usuario }}.
 */
@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    java.util.Optional<Usuario> findByEmpresa_IdEmpresaAndUsuarioLogin(Long empresaId, String usuarioLogin);
    java.util.Optional<Usuario> findByKeycloakUserId(String keycloakUserId);
    java.util.Optional<Usuario> findFirstByCorreoIgnoreCase(String correo);
    java.util.List<Usuario> findAllByEmpresa_IdEmpresaOrderByNombreAsc(Long empresaId);
}
