package com.codevision.pos.domain.entity.devoluciones;

import com.codevision.pos.domain.entity.ventas.DetalleFacturaVenta;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_devolucion_venta")

public class DetalleDevolucionVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_devolucion", nullable = false)
    private Long idDetalleDevolucion;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_devolucion_venta", referencedColumnName = "id_devolucion_venta", nullable = false)
    private DevolucionVenta devolucionVenta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_detalle_venta", referencedColumnName = "id_detalle_venta", nullable = false)
    private DetalleFacturaVenta detalleVenta;
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;
    @Column(name = "valor_unitario", precision = 18, scale = 4, nullable = false)
    private BigDecimal valorUnitario;
    @Column(name = "valor_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal valorTotal;
    @Column(name = "reintegrar_inventario", nullable = false)
    private Boolean reintegrarInventario;
    @Column(name = "estado_producto", nullable = false)
    private String estadoProducto;
}
