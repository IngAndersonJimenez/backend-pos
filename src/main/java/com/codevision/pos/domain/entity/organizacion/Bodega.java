package com.codevision.pos.domain.entity.organizacion;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "bodega")

public class Bodega {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_bodega", nullable = false)
    private Long idBodega;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal", referencedColumnName = "id_sucursal", nullable = false)
    private Sucursal sucursal;
    @Column(name = "codigo", length = 30, nullable = false)
    private String codigo;
    @Column(name = "nombre", length = 120, nullable = false)
    private String nombre;
    @Column(name = "tipo", length = 30, nullable = false)
    private String tipo;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
