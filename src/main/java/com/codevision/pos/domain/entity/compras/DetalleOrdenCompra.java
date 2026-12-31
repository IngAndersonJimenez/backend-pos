package com.codevision.pos.domain.entity.compras;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_orden_compra")
public class DetalleOrdenCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_orden_compra", nullable = false)
    private Long idDetalleOrdenCompra;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_orden_compra", referencedColumnName = "id_orden_compra", nullable = false)
    private OrdenCompra ordenCompra;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_presentacion", referencedColumnName = "id_presentacion", nullable = true)
    private ProductoPresentacion presentacion;

    @Column(name = "factor_a_base", precision = 18, scale = 6, nullable = false)
    private BigDecimal factorABase;

    @Column(name = "cantidad_ordenada", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadOrdenada;

    @Column(name = "cantidad_recibida", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadRecibida;

    @Column(name = "costo_unitario_estimado", precision = 18, scale = 4, nullable = false)
    private BigDecimal costoUnitarioEstimado;

    @Column(name = "subtotal", precision = 18, scale = 2, nullable = false)
    private BigDecimal subtotal;

    @Column(name = "origen_sugerido", nullable = false)
    private Boolean origenSugerido = Boolean.FALSE;
}
