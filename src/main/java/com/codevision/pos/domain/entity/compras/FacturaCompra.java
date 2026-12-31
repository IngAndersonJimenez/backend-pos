package com.codevision.pos.domain.entity.compras;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "factura_compra")

public class FacturaCompra {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_factura_compra", nullable = false)
    private Long idFacturaCompra;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa", referencedColumnName = "id_empresa", nullable = false)
    private Empresa empresa;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal", referencedColumnName = "id_sucursal", nullable = false)
    private Sucursal sucursal;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_proveedor", referencedColumnName = "id_proveedor", nullable = false)
    private Proveedor proveedor;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_orden_compra", referencedColumnName = "id_orden_compra", nullable = true)
    private OrdenCompra ordenCompra;
    @Column(name = "numero_factura", length = 80, nullable = false)
    private String numeroFactura;
    @Column(name = "fecha_emision", nullable = false)
    private LocalDate fechaEmision;
    @Column(name = "fecha_entrega", nullable = true)
    private LocalDateTime fechaEntrega;
    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime fechaRegistro;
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
    @Column(name = "observacion", length = 250, nullable = true)
    private String observacion;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuario;
}
