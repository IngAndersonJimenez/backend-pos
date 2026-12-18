package com.codevision.pos.domain.entity.inventario;

import com.codevision.pos.domain.entity.catalogo.Producto;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "detalle_transferencia_inventario")

public class DetalleTransferenciaInventario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_transferencia", nullable = false)
    private Long idDetalleTransferencia;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_transferencia", referencedColumnName = "id_transferencia", nullable = false)
    private TransferenciaInventario transferencia;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;
    @Column(name = "cantidad_solicitada", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadSolicitada;
    @Column(name = "cantidad_enviada", precision = 18, scale = 3, nullable = true)
    private BigDecimal cantidadEnviada;
    @Column(name = "cantidad_recibida", precision = 18, scale = 3, nullable = true)
    private BigDecimal cantidadRecibida;
}
