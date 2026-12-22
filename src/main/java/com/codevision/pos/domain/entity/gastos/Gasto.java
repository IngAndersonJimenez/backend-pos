package com.codevision.pos.domain.entity.gastos;

import com.codevision.pos.domain.entity.caja.CajaMovimiento;
import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "gasto")
public class Gasto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_gasto", nullable = false)
    private Long idGasto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa", referencedColumnName = "id_empresa", nullable = false)
    private Empresa empresa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_sucursal", referencedColumnName = "id_sucursal", nullable = false)
    private Sucursal sucursal;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_categoria_gasto", referencedColumnName = "id_categoria_gasto", nullable = false)
    private CategoriaGasto categoriaGasto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_medio_pago", referencedColumnName = "id_medio_pago", nullable = false)
    private MedioPago medioPago;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_proveedor", referencedColumnName = "id_proveedor")
    private Proveedor proveedor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caja_sesion", referencedColumnName = "id_caja_sesion")
    private CajaSesion cajaSesion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caja_movimiento", referencedColumnName = "id_caja_movimiento")
    private CajaMovimiento cajaMovimiento;

    @Column(name = "fecha_gasto", nullable = false)
    private LocalDate fechaGasto;

    @Column(name = "concepto", length = 180, nullable = false)
    private String concepto;

    @Column(name = "beneficiario", length = 180)
    private String beneficiario;

    @Column(name = "numero_soporte", length = 80)
    private String numeroSoporte;

    @Column(name = "monto", precision = 18, scale = 2, nullable = false)
    private BigDecimal monto;

    @Column(name = "origen_fondos", length = 20, nullable = false)
    private String origenFondos;

    @Column(name = "estado", length = 20, nullable = false)
    private String estado;

    @Column(name = "observacion", length = 300)
    private String observacion;

    @Column(name = "motivo_anulacion", length = 250)
    private String motivoAnulacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario")
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario_anulacion", referencedColumnName = "id_usuario")
    private Usuario usuarioAnulacion;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;

    @Column(name = "anulado_en")
    private LocalDateTime anuladoEn;
}
