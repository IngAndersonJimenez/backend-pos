package com.codevision.pos.domain.entity.inventario;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.compras.DetalleFacturaCompra;
import com.codevision.pos.domain.entity.organizacion.Bodega;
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
@Table(name = "inventario_lote")

public class InventarioLote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_lote", nullable = false)
    private Long idLote;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bodega", referencedColumnName = "id_bodega", nullable = false)
    private Bodega bodega;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_detalle_compra", referencedColumnName = "id_detalle_compra")
    private DetalleFacturaCompra detalleCompra;
    @Column(name = "numero_lote", length = 80)
    private String numeroLote;
    @Column(name = "fecha_fabricacion", nullable = true)
    private LocalDate fechaFabricacion;
    @Column(name = "fecha_vencimiento", nullable = true)
    private LocalDate fechaVencimiento;
    @Column(name = "cantidad_inicial", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadInicial;
    @Column(name = "cantidad_disponible", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadDisponible;
    @Column(name = "cantidad_reservada", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadReservada = new BigDecimal("0.000");
    @Column(name = "costo_unitario", precision = 18, scale = 4, nullable = false)
    private BigDecimal costoUnitario;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
}
