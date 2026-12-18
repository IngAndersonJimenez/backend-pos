package com.codevision.pos.domain.entity.organizacion;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "usuario")

public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario", nullable = false)
    private Long idUsuario;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa", referencedColumnName = "id_empresa", nullable = false)
    private Empresa empresa;
    @Column(name = "nombre", length = 120, nullable = false)
    private String nombre;
    @Column(name = "correo", length = 150, nullable = true)
    private String correo;
    @Column(name = "keycloak_user_id", length = 36, nullable = true, unique = true)
    private String keycloakUserId;
    @Column(name = "usuario_login", length = 80, nullable = false)
    private String usuarioLogin;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
    @Column(name = "actualizado_en", nullable = true)
    private LocalDateTime actualizadoEn;
}
