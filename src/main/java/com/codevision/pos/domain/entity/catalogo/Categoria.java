package com.codevision.pos.domain.entity.catalogo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "categoria")

public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_categoria", nullable = false)
    private Long idCategoria;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_categoria_padre", referencedColumnName = "id_categoria", nullable = true)
    private Categoria categoriaPadre;
    @Column(name = "descripcion", length = 120, nullable = false)
    private String descripcion;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
