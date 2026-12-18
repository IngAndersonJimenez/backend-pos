package com.codevision.pos.domain.entity.pagos;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "medio_pago")

public class MedioPago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_medio_pago", nullable = false)
    private Long idMedioPago;
    @Column(name = "codigo", length = 30, nullable = false)
    private String codigo;
    @Column(name = "descripcion", length = 80, nullable = false)
    private String descripcion;
    @Column(name = "requiere_referencia", nullable = false)
    private Boolean requiereReferencia;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
