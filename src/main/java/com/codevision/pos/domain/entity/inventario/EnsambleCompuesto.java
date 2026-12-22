package com.codevision.pos.domain.entity.inventario;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "ensamble_compuesto")
public class EnsambleCompuesto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ensamble", nullable = false)
    private Long idEnsamble;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto_compuesto", referencedColumnName = "id_producto", nullable = false)
    private Producto productoCompuesto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_bodega", referencedColumnName = "id_bodega", nullable = false)
    private Bodega bodega;

    @Column(name = "tipo_operacion", length = 20, nullable = false)
    private String tipoOperacion;

    @Column(name = "cantidad", precision = 18, scale = 3, nullable = false)
    private BigDecimal cantidad;

    @Column(name = "observacion", length = 250)
    private String observacion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario")
    private Usuario usuario;

    @Column(name = "fecha_operacion", nullable = false)
    private LocalDateTime fechaOperacion;

    @PrePersist
    void prePersist() {
        if (fechaOperacion == null) fechaOperacion = LocalDateTime.now();
    }
}
