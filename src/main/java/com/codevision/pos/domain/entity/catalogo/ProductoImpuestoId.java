package com.codevision.pos.domain.entity.catalogo;

import java.io.Serializable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
public class ProductoImpuestoId implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long idProducto;
    private Long idImpuesto;
}
