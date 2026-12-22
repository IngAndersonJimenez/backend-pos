package com.codevision.pos.domain.entity.inventario;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.organizacion.Bodega;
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
@Table(name = "inventario")

public class Inventario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_inventario", nullable = false)
    private Long idInventario;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bodega", referencedColumnName = "id_bodega", nullable = false)
    private Bodega bodega;
    @Column(name = "unidades_disponibles", precision = 18, scale = 3, nullable = false)
    private BigDecimal unidadesDisponibles;
    @Column(name = "unidades_reservadas", precision = 18, scale = 3, nullable = false)
    private BigDecimal unidadesReservadas = new BigDecimal("0.000");
    @Column(name = "costo_promedio", precision = 18, scale = 4, nullable = false)
    private BigDecimal costoPromedio;
    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;
}
