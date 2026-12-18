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
@Table(name = "sucursal")

public class Sucursal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_sucursal", nullable = false)
    private Long idSucursal;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa", referencedColumnName = "id_empresa", nullable = false)
    private Empresa empresa;
    @Column(name = "codigo", length = 30, nullable = false)
    private String codigo;
    @Column(name = "nombre", length = 120, nullable = false)
    private String nombre;
    @Column(name = "direccion", length = 220, nullable = true)
    private String direccion;
    @Column(name = "telefono", length = 40, nullable = true)
    private String telefono;
    @Column(name = "ciudad", length = 100, nullable = true)
    private String ciudad;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
    @Column(name = "actualizado_en", nullable = true)
    private LocalDateTime actualizadoEn;
}
