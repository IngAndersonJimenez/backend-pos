package com.codevision.pos.domain.entity.catalogo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "producto_presentacion")

public class ProductoPresentacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_presentacion", nullable = false)
    private Long idPresentacion;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;
    @Column(name = "nombre", length = 80, nullable = false)
    private String nombre;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_medida", referencedColumnName = "id_medida", nullable = false)
    private Medida medida;
    @Column(name = "factor_a_base", precision = 18, scale = 6, nullable = false)
    private BigDecimal factorABase;
    @Column(name = "descuento_volumen_pct", precision = 5, scale = 2, nullable = false)
    private BigDecimal descuentoVolumenPct = BigDecimal.ZERO;
    @Column(name = "permite_compra", nullable = false)
    private Boolean permiteCompra;
    @Column(name = "permite_venta", nullable = false)
    private Boolean permiteVenta;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
