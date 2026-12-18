package com.codevision.pos.domain.entity.catalogo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "medida")

public class Medida {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_medida", nullable = false)
    private Long idMedida;
    @Column(name = "descripcion", length = 100, nullable = false)
    private String descripcion;
    @Column(name = "abreviatura", length = 20, nullable = false)
    private String abreviatura;
    @Column(name = "tipo_medida", nullable = false)
    private String tipoMedida;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
