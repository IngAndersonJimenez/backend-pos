package com.codevision.pos.domain.entity.organizacion;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "numeracion_documento")
public class NumeracionDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_numeracion", nullable = false)
    private Long idNumeracion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal", referencedColumnName = "id_sucursal", nullable = false)
    private Sucursal sucursal;

    @Column(name = "tipo_documento", length = 30, nullable = false)
    private String tipoDocumento;

    @Column(name = "prefijo", length = 20, nullable = false)
    private String prefijo;

    @Column(name = "numero_inicial", nullable = false)
    private Long numeroInicial;

    @Column(name = "numero_final")
    private Long numeroFinal;

    @Column(name = "consecutivo_actual", nullable = false)
    private Long consecutivoActual;

    @Column(name = "resolucion", length = 100)
    private String resolucion;

    @Column(name = "fecha_inicio_vigencia")
    private LocalDate fechaInicioVigencia;

    @Column(name = "fecha_fin_vigencia")
    private LocalDate fechaFinVigencia;

    @Column(name = "activo", nullable = false)
    private Boolean activo;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;
}
