package com.codevision.pos.domain.entity.terceros;

import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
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
@Table(name = "producto_proveedor")
@IdClass(ProductoProveedorId.class)
public class ProductoProveedor {

    @Id
    @Column(name = "id_producto", nullable = false)
    private Long idProducto;
    @Id
    @Column(name = "id_proveedor", nullable = false)
    private Long idProveedor;
    @Column(name = "codigo_producto_proveedor", length = 80, nullable = true)
    private String codigoProductoProveedor;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_presentacion", referencedColumnName = "id_presentacion", nullable = true)
    private ProductoPresentacion presentacion;
    @Column(name = "costo_referencia", precision = 18, scale = 4, nullable = true)
    private BigDecimal costoReferencia;
    @Column(name = "dias_reposicion", nullable = true)
    private Integer diasReposicion;
    @Column(name = "proveedor_preferido", nullable = false)
    private Boolean proveedorPreferido;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
