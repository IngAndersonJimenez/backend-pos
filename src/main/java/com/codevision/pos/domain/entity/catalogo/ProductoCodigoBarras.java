package com.codevision.pos.domain.entity.catalogo;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "producto_codigo_barras")

public class ProductoCodigoBarras {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_codigo_barras", nullable = false)
    private Long idCodigoBarras;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;
    @Column(name = "codigo_barras", length = 50, nullable = false)
    private String codigoBarras;
    @Column(name = "tipo_codigo", nullable = false)
    private String tipoCodigo;
    @Column(name = "factor_conversion", precision = 18, scale = 6, nullable = false)
    private BigDecimal factorConversion;
    @Column(name = "es_principal", nullable = false)
    private Boolean esPrincipal;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
