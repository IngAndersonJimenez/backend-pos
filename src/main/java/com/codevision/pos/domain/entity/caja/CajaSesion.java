package com.codevision.pos.domain.entity.caja;

import com.codevision.pos.domain.entity.organizacion.Usuario;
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
@Table(name = "caja_sesion")
public class CajaSesion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_caja_sesion", nullable = false)
    private Long idCajaSesion;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caja", referencedColumnName = "id_caja", nullable = false)
    private Caja caja;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_apertura", referencedColumnName = "id_usuario", nullable = false)
    private Usuario usuarioApertura;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_cierre", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuarioCierre;
    @Column(name = "fecha_apertura", nullable = false)
    private LocalDateTime fechaApertura;
    @Column(name = "fecha_cierre", nullable = true)
    private LocalDateTime fechaCierre;
    @Column(name = "saldo_inicial", precision = 18, scale = 2, nullable = false)
    private BigDecimal saldoInicial;
    @Column(name = "efectivo_esperado", precision = 18, scale = 2, nullable = true)
    private BigDecimal efectivoEsperado;
    @Column(name = "efectivo_contado", precision = 18, scale = 2, nullable = true)
    private BigDecimal efectivoContado;
    @Column(name = "diferencia", precision = 18, scale = 2, nullable = true)
    private BigDecimal diferencia;
    @Column(name = "estado", nullable = false)
    private String estado;
}
