package com.codevision.pos.domain.entity.inventario;

import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transferencia_inventario")

public class TransferenciaInventario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_transferencia", nullable = false)
    private Long idTransferencia;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bodega_origen", referencedColumnName = "id_bodega", nullable = false)
    private Bodega bodegaOrigen;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bodega_destino", referencedColumnName = "id_bodega", nullable = false)
    private Bodega bodegaDestino;
    @Column(name = "fecha_solicitud", nullable = false)
    private LocalDateTime fechaSolicitud;
    @Column(name = "fecha_confirmacion", nullable = true)
    private LocalDateTime fechaConfirmacion;
    @Column(name = "estado", nullable = false)
    private String estado;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuario;
    @Column(name = "observacion", length = 250, nullable = true)
    private String observacion;
}
