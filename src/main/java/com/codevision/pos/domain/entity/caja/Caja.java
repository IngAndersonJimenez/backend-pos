package com.codevision.pos.domain.entity.caja;

import com.codevision.pos.domain.entity.organizacion.Sucursal;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "caja")
public class Caja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_caja", nullable = false)
    private Long idCaja;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal", referencedColumnName = "id_sucursal", nullable = false)
    private Sucursal sucursal;
    @Column(name = "codigo", length = 30, nullable = false)
    private String codigo;
    @Column(name = "descripcion", length = 100, nullable = false)
    private String descripcion;
    @Column(name = "activa", nullable = false)
    private Boolean activa;
}
