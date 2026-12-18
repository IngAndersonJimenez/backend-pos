package com.codevision.pos.domain.entity.compras;

import com.codevision.pos.domain.entity.catalogo.Impuesto;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_compra_impuesto")

public class DetalleCompraImpuesto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_compra_impuesto", nullable = false)
    private Long idDetalleCompraImpuesto;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_detalle_compra", referencedColumnName = "id_detalle_compra", nullable = false)
    private DetalleFacturaCompra detalleCompra;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_impuesto", referencedColumnName = "id_impuesto", nullable = false)
    private Impuesto impuesto;
    @Column(name = "codigo_impuesto_snapshot", length = 30, nullable = false)
    private String codigoImpuestoSnapshot;
    @Column(name = "tarifa_snapshot", precision = 9, scale = 4, nullable = false)
    private BigDecimal tarifaSnapshot;
    @Column(name = "base_gravable", precision = 18, scale = 2, nullable = false)
    private BigDecimal baseGravable;
    @Column(name = "valor_impuesto", precision = 18, scale = 2, nullable = false)
    private BigDecimal valorImpuesto;
}
