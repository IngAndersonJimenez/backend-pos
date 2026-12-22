package com.codevision.pos.domain.entity.catalogo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "producto_componente")
public class ProductoComponente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto_componente", nullable = false)
    private Long idProductoComponente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto_padre", referencedColumnName = "id_producto", nullable = false)
    private Producto productoPadre;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto_hijo", referencedColumnName = "id_producto", nullable = false)
    private Producto productoHijo;

    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;

    @Column(name = "activo", nullable = false)
    private Boolean activo = Boolean.TRUE;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    void prePersist() {
        if (creadoEn == null) creadoEn = LocalDateTime.now();
        if (activo == null) activo = Boolean.TRUE;
    }
}
