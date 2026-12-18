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
@Table(name = "empresa")

public class Empresa {

    @Id
    @Column(name = "id_empresa", nullable = false)
    private Long idEmpresa;
    @Column(name = "tipo_documento", length = 20, nullable = false)
    private String tipoDocumento;
    @Column(name = "numero_documento", length = 30, nullable = false)
    private String numeroDocumento;
    @Column(name = "razon_social", length = 180, nullable = false)
    private String razonSocial;
    @Column(name = "nombre_comercial", length = 180, nullable = true)
    private String nombreComercial;
    @Column(name = "correo", length = 150, nullable = true)
    private String correo;
    @Column(name = "telefono", length = 40, nullable = true)
    private String telefono;
    @Column(name = "direccion", length = 220, nullable = true)
    private String direccion;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
    @Column(name = "actualizado_en", nullable = true)
    private LocalDateTime actualizadoEn;
}
