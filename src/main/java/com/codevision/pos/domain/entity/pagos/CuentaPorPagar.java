package com.codevision.pos.domain.entity.pagos;

import com.codevision.pos.domain.entity.compras.FacturaCompra;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "cuenta_por_pagar")

public class CuentaPorPagar {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cuenta_por_pagar", nullable = false)
    private Long idCuentaPorPagar;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_factura_compra", referencedColumnName = "id_factura_compra", nullable = false)
    private FacturaCompra facturaCompra;
    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;
    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDate fechaVencimiento;
    @Column(name = "valor_original", precision = 18, scale = 2, nullable = false)
    private BigDecimal valorOriginal;
    @Column(name = "saldo_pendiente", precision = 18, scale = 2, nullable = false)
    private BigDecimal saldoPendiente;
    @Column(name = "estado", nullable = false)
    private String estado;
}
