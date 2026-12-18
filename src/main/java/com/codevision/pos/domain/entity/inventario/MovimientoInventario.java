package com.codevision.pos.domain.entity.inventario;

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
@Table(name = "movimiento_inventario")

public class MovimientoInventario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_movimiento", nullable = false)
    private Long idMovimiento;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_inventario", referencedColumnName = "id_inventario", nullable = false)
    private Inventario inventario;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_tipo_movimiento", referencedColumnName = "id_tipo_movimiento", nullable = false)
    private TipoMovimientoInventario tipoMovimiento;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_lote", referencedColumnName = "id_lote", nullable = true)
    private InventarioLote lote;
    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;
    @Column(name = "cantidad_firmada", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadFirmada;
    @Column(name = "stock_anterior", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockAnterior;
    @Column(name = "stock_posterior", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockPosterior;
    @Column(name = "costo_unitario", precision = 18, scale = 4, nullable = true)
    private BigDecimal costoUnitario;
    @Column(name = "documento_tipo", length = 40, nullable = true)
    private String documentoTipo;
    @Column(name = "documento_id", nullable = true)
    private Long documentoId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_movimiento_reversa", referencedColumnName = "id_movimiento", nullable = true)
    private MovimientoInventario movimientoReversa;
    @Column(name = "observacion", length = 250, nullable = true)
    private String observacion;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuario;
    @Column(name = "fecha_movimiento", nullable = false)
    private LocalDateTime fechaMovimiento;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
}
