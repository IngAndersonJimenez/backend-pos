package com.codevision.pos.domain.entity.catalogo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "marca")

public class Marca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_marca", nullable = false)
    private Long idMarca;
    @Column(name = "descripcion", length = 120, nullable = false)
    private String descripcion;
    @Column(name = "abreviatura", length = 40, nullable = true)
    private String abreviatura;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
