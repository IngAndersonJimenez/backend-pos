package com.codevision.pos.domain.entity.catalogo;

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
@Table(name = "producto_precio_historial")

public class ProductoPrecioHistorial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto_precio", nullable = false)
    private Long idProductoPrecio;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;
    @Column(name = "precio_venta", precision = 18, scale = 4, nullable = false)
    private BigDecimal precioVenta;
    @Column(name = "precio_compra_referencia", precision = 18, scale = 4, nullable = true)
    private BigDecimal precioCompraReferencia;
    @Column(name = "margen_porcentaje", precision = 7, scale = 4, nullable = true)
    private BigDecimal margenPorcentaje;
    @Column(name = "fecha_inicio", nullable = false)
    private LocalDateTime fechaInicio;
    @Column(name = "fecha_fin", nullable = true)
    private LocalDateTime fechaFin;
    @Column(name = "motivo", length = 180, nullable = true)
    private String motivo;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", referencedColumnName = "id_usuario", nullable = true)
    private Usuario usuario;
}
