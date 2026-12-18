package com.codevision.pos.domain.entity.promociones;

import jakarta.persistence.*;
import jakarta.persistence.IdClass;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "promocion_producto")
@IdClass(PromocionProductoId.class)
public class PromocionProducto {

    @Id
    @Column(name = "id_promocion", nullable = false)
    private Long idPromocion;
    @Id
    @Column(name = "id_producto", nullable = false)
    private Long idProducto;
}
