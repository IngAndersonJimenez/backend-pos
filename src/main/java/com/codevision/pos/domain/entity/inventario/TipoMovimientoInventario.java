package com.codevision.pos.domain.entity.inventario;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tipo_movimiento_inventario")

public class TipoMovimientoInventario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tipo_movimiento", nullable = false)
    private Long idTipoMovimiento;
    @Column(name = "codigo", length = 30, nullable = false)
    private String codigo;
    @Column(name = "descripcion", length = 100, nullable = false)
    private String descripcion;
    @Column(name = "naturaleza", nullable = false)
    private String naturaleza;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
