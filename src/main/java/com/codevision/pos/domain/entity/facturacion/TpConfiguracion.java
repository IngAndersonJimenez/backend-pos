package com.codevision.pos.domain.entity.facturacion;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tp_configuracion")
public class TpConfiguracion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tp_configuracion", nullable = false)
    private Long idTpConfiguracion;

    @Column(name = "descripcion_parametro", length = 255, nullable = false, unique = true)
    private String descripcionParametro;

    @Column(name = "valor1", length = 1024)
    private String valor1;

    @Column(name = "valor2", length = 500)
    private String valor2;

    @Column(name = "activo", nullable = false)
    private Boolean activo = Boolean.TRUE;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_modificacion")
    private LocalDateTime fechaModificacion;

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (fechaCreacion == null) fechaCreacion = now;
        if (fechaModificacion == null) fechaModificacion = now;
        if (activo == null) activo = Boolean.TRUE;
    }

    @PreUpdate
    void preUpdate() {
        fechaModificacion = LocalDateTime.now();
    }
}
