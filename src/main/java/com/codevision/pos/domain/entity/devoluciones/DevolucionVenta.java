package com.codevision.pos.domain.entity.devoluciones;

import com.codevision.pos.domain.entity.organizacion.Usuario;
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
@Table(name = "devolucion_venta")

public class DevolucionVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_devolucion_venta", nullable = false)
    private Long idDevolucionVenta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_factura_venta", referencedColumnName = "id_factura_venta", nullable = false)
    private FacturaVenta facturaVenta;
    @Column(name = "fecha_devolucion", nullable = false)
    private LocalDateTime fechaDevolucion;
    @Column(name = "motivo", length = 220, nullable = false)
    private String motivo;
    @Column(name = "valor_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal valorTotal;
    @Column(name = "estado", nullable = false)
    private String estado;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuario;
}
