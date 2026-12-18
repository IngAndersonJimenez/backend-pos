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
@Table(name = "caja_movimiento")
public class CajaMovimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_caja_movimiento", nullable = false)
    private Long idCajaMovimiento;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caja_sesion", referencedColumnName = "id_caja_sesion", nullable = false)
    private CajaSesion cajaSesion;
    @Column(name = "tipo", nullable = false)
    private String tipo;
    @Column(name = "concepto", length = 150, nullable = false)
    private String concepto;
    @Column(name = "valor", precision = 18, scale = 2, nullable = false)
    private BigDecimal valor;
    @Column(name = "naturaleza", nullable = false)
    private String naturaleza;
    @Column(name = "documento_tipo", length = 40, nullable = true)
    private String documentoTipo;
    @Column(name = "documento_id", nullable = true)
    private Long documentoId;
    @Column(name = "referencia", length = 120, nullable = true)
    private String referencia;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuario;
    @Column(name = "fecha_movimiento", nullable = false)
    private LocalDateTime fechaMovimiento;
}
