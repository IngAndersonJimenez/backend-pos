package com.codevision.pos.domain.entity.pagos;

import com.codevision.pos.domain.entity.ventas.FacturaVenta;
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
@Table(name = "venta_pago")

public class VentaPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_venta_pago", nullable = false)
    private Long idVentaPago;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_factura_venta", referencedColumnName = "id_factura_venta", nullable = false)
    private FacturaVenta facturaVenta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_medio_pago", referencedColumnName = "id_medio_pago", nullable = false)
    private MedioPago medioPago;
    @Column(name = "valor", precision = 18, scale = 2, nullable = false)
    private BigDecimal valor;
    @Column(name = "referencia", length = 120, nullable = true)
    private String referencia;
    @Column(name = "fecha_pago", nullable = false)
    private LocalDateTime fechaPago;
    @Column(name = "estado", nullable = false)
    private String estado;
}
