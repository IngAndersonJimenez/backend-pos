package com.codevision.pos.domain.entity.ventas;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_factura_venta")

public class DetalleFacturaVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_venta", nullable = false)
    private Long idDetalleVenta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_factura_venta", referencedColumnName = "id_factura_venta", nullable = false)
    private FacturaVenta facturaVenta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_presentacion", referencedColumnName = "id_presentacion", nullable = true)
    private ProductoPresentacion presentacion;
    @Column(name = "sku_snapshot", length = 60, nullable = false)
    private String skuSnapshot;
    @Column(name = "descripcion_snapshot", length = 180, nullable = false)
    private String descripcionSnapshot;
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;
    @Column(name = "factor_a_base", precision = 18, scale = 6, nullable = false)
    private BigDecimal factorABase;
    @Column(name = "cantidad_base", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadBase;
    @Column(name = "precio_unitario", precision = 18, scale = 4, nullable = false)
    private BigDecimal precioUnitario;
    @Column(name = "descuento", precision = 18, scale = 2, nullable = false)
    private BigDecimal descuento;
    @Column(name = "subtotal", precision = 18, scale = 2, nullable = false)
    private BigDecimal subtotal;
    @Column(name = "impuesto_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal impuestoTotal;
    @Column(name = "total", precision = 18, scale = 2, nullable = false)
    private BigDecimal total;
}
