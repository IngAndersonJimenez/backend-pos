package com.codevision.pos.domain.entity.pagos;

import com.codevision.pos.domain.entity.organizacion.Usuario;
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
@Table(name = "pago_compra")

public class PagoCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pago_compra", nullable = false)
    private Long idPagoCompra;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cuenta_por_pagar", referencedColumnName = "id_cuenta_por_pagar", nullable = false)
    private CuentaPorPagar cuentaPorPagar;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_medio_pago", referencedColumnName = "id_medio_pago", nullable = false)
    private MedioPago medioPago;
    @Column(name = "valor_pagado", precision = 18, scale = 2, nullable = false)
    private BigDecimal valorPagado;
    @Column(name = "fecha_pago", nullable = false)
    private LocalDateTime fechaPago;
    @Column(name = "referencia", length = 120, nullable = true)
    private String referencia;
    @Column(name = "estado", nullable = false)
    private String estado;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuario;
}
