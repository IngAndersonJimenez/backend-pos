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
@Table(name = "impuesto")

public class Impuesto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_impuesto", nullable = false)
    private Long idImpuesto;
    @Column(name = "codigo", length = 30, nullable = false)
    private String codigo;
    @Column(name = "descripcion", length = 120, nullable = false)
    private String descripcion;
    @Column(name = "porcentaje", precision = 9, scale = 4, nullable = false)
    private BigDecimal porcentaje;
    @Column(name = "tipo", nullable = false)
    private String tipo;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
