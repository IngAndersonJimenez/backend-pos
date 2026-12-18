package com.codevision.pos.domain.entity.inventario;

import jakarta.persistence.*;
import jakarta.persistence.IdClass;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "producto_abastecimiento")
@IdClass(ProductoAbastecimientoId.class)
public class ProductoAbastecimiento {

    @Id
    @Column(name = "id_producto", nullable = false)
    private Long idProducto;
    @Id
    @Column(name = "id_bodega", nullable = false)
    private Long idBodega;
    @Column(name = "stock_minimo", precision = 18, scale = 3, nullable = false)
    private BigDecimal stockMinimo;
    @Column(name = "stock_maximo", precision = 18, scale = 3, nullable = true)
    private BigDecimal stockMaximo;
    @Column(name = "punto_reorden", precision = 18, scale = 3, nullable = true)
    private BigDecimal puntoReorden;
    @Column(name = "cantidad_seguridad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidadSeguridad;
    @Column(name = "dias_reposicion", nullable = false)
    private Integer diasReposicion;
}
