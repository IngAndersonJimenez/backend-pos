package com.codevision.pos.domain.entity.devoluciones;

import com.codevision.pos.domain.entity.compras.FacturaCompra;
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
@Table(name = "devolucion_compra")

public class DevolucionCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_devolucion_compra", nullable = false)
    private Long idDevolucionCompra;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_factura_compra", referencedColumnName = "id_factura_compra", nullable = false)
    private FacturaCompra facturaCompra;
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
