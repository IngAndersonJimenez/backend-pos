package com.codevision.pos.domain.entity.promociones;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "promocion")

public class Promocion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_promocion", nullable = false)
    private Long idPromocion;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa", referencedColumnName = "id_empresa", nullable = false)
    private Empresa empresa;
    @Column(name = "nombre", length = 120, nullable = false)
    private String nombre;
    @Column(name = "descripcion", length = 250, nullable = true)
    private String descripcion;
    @Column(name = "tipo", nullable = false)
    private String tipo;
    @Column(name = "valor", precision = 18, scale = 4, nullable = false)
    private BigDecimal valor;
    @Column(name = "fecha_inicio", nullable = false)
    private LocalDateTime fechaInicio;
    @Column(name = "fecha_fin", nullable = false)
    private LocalDateTime fechaFin;
    @Column(name = "estado", nullable = false)
    private String estado;
}
