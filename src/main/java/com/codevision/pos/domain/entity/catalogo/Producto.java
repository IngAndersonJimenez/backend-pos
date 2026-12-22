package com.codevision.pos.domain.entity.catalogo;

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
@Table(name = "producto")

public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto", nullable = false)
    private Long idProducto;
    @Column(name = "sku", length = 60, nullable = false)
    private String sku;
    @Column(name = "descripcion", length = 180, nullable = false)
    private String descripcion;
    @Column(name = "nombre_factura", length = 180, nullable = true)
    private String nombreFactura;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_marca", referencedColumnName = "id_marca", nullable = true)
    private Marca marca;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_categoria", referencedColumnName = "id_categoria", nullable = true)
    private Categoria categoria;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_agrupacion", referencedColumnName = "id_agrupacion", nullable = true)
    private Agrupacion agrupacion;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_medida_inventario", referencedColumnName = "id_medida", nullable = false)
    private Medida medidaInventario;
    @Column(name = "permite_fraccion", nullable = false)
    private Boolean permiteFraccion;
    @Column(name = "controla_vencimiento", nullable = false)
    private Boolean controlaVencimiento;
    @Column(name = "es_compuesto", nullable = false)
    private Boolean esCompuesto = Boolean.FALSE;
    @Column(name = "gramos_azucar", precision = 10, scale = 3, nullable = true)
    private BigDecimal gramosAzucar;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;
    @Column(name = "actualizado_en", nullable = true)
    private LocalDateTime actualizadoEn;
}
