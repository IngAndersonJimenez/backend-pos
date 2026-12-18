package com.codevision.pos.domain.entity.catalogo;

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
@Table(name = "producto_impuesto")
@IdClass(ProductoImpuestoId.class)
public class ProductoImpuesto {

    @Id
    @Column(name = "id_producto", nullable = false)
    private Long idProducto;
    @Id
    @Column(name = "id_impuesto", nullable = false)
    private Long idImpuesto;
    @Column(name = "valor_especifico", precision = 18, scale = 4, nullable = true)
    private BigDecimal valorEspecifico;
    @Column(name = "incluido_en_precio", nullable = false)
    private Boolean incluidoEnPrecio;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
