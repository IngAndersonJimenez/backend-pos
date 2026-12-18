package com.codevision.pos.domain.entity.analitica;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.organizacion.Bodega;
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
@Table(name = "rotacion_producto")
public class RotacionProducto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_rotacion_producto", nullable = false)
    private Long idRotacionProducto;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bodega", referencedColumnName = "id_bodega", nullable = false)
    private Bodega bodega;
    @Column(name = "fecha_periodo", nullable = false)
    private LocalDate fechaPeriodo;
    @Column(name = "granularidad", nullable = false)
    private String granularidad;
    @Column(name = "cantidad_vendida", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadVendida;
    @Column(name = "valor_venta", precision = 18, scale = 2, nullable = false)
    private BigDecimal valorVenta;
}
