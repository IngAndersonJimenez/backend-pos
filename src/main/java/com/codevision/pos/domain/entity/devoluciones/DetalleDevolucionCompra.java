package com.codevision.pos.domain.entity.devoluciones;

import com.codevision.pos.domain.entity.compras.DetalleFacturaCompra;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_devolucion_compra")

public class DetalleDevolucionCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_devolucion_compra", nullable = false)
    private Long idDetalleDevolucionCompra;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_devolucion_compra", referencedColumnName = "id_devolucion_compra", nullable = false)
    private DevolucionCompra devolucionCompra;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_detalle_compra", referencedColumnName = "id_detalle_compra", nullable = false)
    private DetalleFacturaCompra detalleCompra;
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;
    @Column(name = "costo_unitario", precision = 18, scale = 4, nullable = false)
    private BigDecimal costoUnitario;
    @Column(name = "valor_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal valorTotal;
}
