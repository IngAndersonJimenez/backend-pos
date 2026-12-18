package com.codevision.pos.domain.entity.inventario;

import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_venta_lote")

public class DetalleVentaLote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_venta_lote", nullable = false)
    private Long idDetalleVentaLote;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_detalle_venta", referencedColumnName = "id_detalle_venta", nullable = false)
    private DetalleFacturaVenta detalleVenta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_lote", referencedColumnName = "id_lote", nullable = false)
    private InventarioLote lote;
    @Column(name = "cantidad_base", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadBase;
    @Column(name = "costo_unitario", precision = 18, scale = 4, nullable = false)
    private BigDecimal costoUnitario;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
}
