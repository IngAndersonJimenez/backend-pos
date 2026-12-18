package com.codevision.pos.domain.entity.ventas;

import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.Cliente;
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
@Table(name = "factura_venta")

public class FacturaVenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_factura_venta", nullable = false)
    private Long idFacturaVenta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal", referencedColumnName = "id_sucursal", nullable = false)
    private Sucursal sucursal;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bodega", referencedColumnName = "id_bodega", nullable = false)
    private Bodega bodega;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caja_sesion", referencedColumnName = "id_caja_sesion", nullable = true)
    private CajaSesion cajaSesion;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cliente", referencedColumnName = "id_cliente", nullable = true)
    private Cliente cliente;
    @Column(name = "consecutivo", length = 80, nullable = false)
    private String consecutivo;
    @Column(name = "idempotency_key", length = 64, nullable = true, unique = true)
    private String idempotencyKey;
    @Column(name = "tipo_documento", length = 30, nullable = false)
    private String tipoDocumento;
    @Column(name = "numero_documento_cliente", length = 30, nullable = true)
    private String numeroDocumentoCliente;
    @Column(name = "nombre_cliente_snapshot", length = 180, nullable = true)
    private String nombreClienteSnapshot;
    @Column(name = "fecha_venta", nullable = false)
    private LocalDateTime fechaVenta;
    @Column(name = "cantidad_total", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadTotal;
    @Column(name = "subtotal", precision = 18, scale = 2, nullable = false)
    private BigDecimal subtotal;
    @Column(name = "descuento_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal descuentoTotal;
    @Column(name = "impuesto_total", precision = 18, scale = 2, nullable = false)
    private BigDecimal impuestoTotal;
    @Column(name = "total", precision = 18, scale = 2, nullable = false)
    private BigDecimal total;
    @Column(name = "estado", nullable = false)
    private String estado;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuario;
}
