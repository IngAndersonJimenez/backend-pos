package com.codevision.pos.domain.entity.promociones;

import java.io.Serializable;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode
public class PromocionProductoId implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long idPromocion;
    private Long idProducto;
}
