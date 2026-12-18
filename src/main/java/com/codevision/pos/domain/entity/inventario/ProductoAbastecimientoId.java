package com.codevision.pos.domain.entity.inventario;

import java.io.Serializable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
public class ProductoAbastecimientoId implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long idProducto;
    private Long idBodega;
}
