package com.codevision.pos.domain.entity.catalogo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "agrupacion")

public class Agrupacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_agrupacion", nullable = false)
    private Long idAgrupacion;
    @Column(name = "descripcion", length = 120, nullable = false)
    private String descripcion;
    @Column(name = "abreviatura", length = 40, nullable = true)
    private String abreviatura;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
