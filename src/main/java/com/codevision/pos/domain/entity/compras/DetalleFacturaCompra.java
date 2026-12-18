package com.codevision.pos.domain.entity.compras;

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
@Table(name = "detalle_factura_compra")

public class DetalleFacturaCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_compra", nullable = false)
    private Long idDetalleCompra;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_factura_compra", referencedColumnName = "id_factura_compra", nullable = false)
    private FacturaCompra facturaCompra;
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
    @Column(name = "cantidad_presentacion", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadPresentacion;
    @Column(name = "factor_a_base", precision = 18, scale = 6, nullable = false)
    private BigDecimal factorABase;
    @Column(name = "cantidad_base", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadBase;
    @Column(name = "costo_unitario_base", precision = 18, scale = 4, nullable = false)
    private BigDecimal costoUnitarioBase;
    @Column(name = "descuento", precision = 18, scale = 2, nullable = false)
    private BigDecimal descuento;
    @Column(name = "subtotal", precision = 18, scale = 2, nullable = false)
    private BigDecimal subtotal;
    @Column(name = "impuesto_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal impuestoTotal;
    @Column(name = "total", precision = 18, scale = 2, nullable = false)
    private BigDecimal total;
}
