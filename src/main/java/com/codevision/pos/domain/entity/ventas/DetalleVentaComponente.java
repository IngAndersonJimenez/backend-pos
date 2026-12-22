package com.codevision.pos.domain.entity.ventas;

import com.codevision.pos.domain.entity.catalogo.Producto;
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
@Table(name = "detalle_venta_componente")
public class DetalleVentaComponente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_venta_componente", nullable = false)
    private Long idDetalleVentaComponente;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_detalle_venta", referencedColumnName = "id_detalle_venta", nullable = false)
    private DetalleFacturaVenta detalleVenta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto_hijo", referencedColumnName = "id_producto", nullable = false)
    private Producto productoHijo;

    @Column(name = "sku_snapshot", length = 60, nullable = false)
    private String skuSnapshot;

    @Column(name = "descripcion_snapshot", length = 180, nullable = false)
    private String descripcionSnapshot;

    @Column(name = "cantidad_por_unidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadPorUnidad;

    @Column(name = "cantidad_total", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadTotal;

    @Column(name = "costo_unitario_snapshot", precision = 18, scale = 4, nullable = false)
    private BigDecimal costoUnitarioSnapshot;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    void prePersist() {
        if (creadoEn == null) creadoEn = LocalDateTime.now();
        if (costoUnitarioSnapshot == null) costoUnitarioSnapshot = BigDecimal.ZERO;
    }
}
