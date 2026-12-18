package com.codevision.pos.domain.entity.terceros;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.catalogo.ProductoPresentacion;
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
@Table(name = "producto_proveedor_alias")
public class ProductoProveedorAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_alias", nullable = false)
    private Long idAlias;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_proveedor", referencedColumnName = "id_proveedor", nullable = false)
    private Proveedor proveedor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_producto", referencedColumnName = "id_producto", nullable = false)
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_presentacion", referencedColumnName = "id_presentacion", nullable = true)
    private ProductoPresentacion presentacion;

    @Column(name = "codigo_externo", length = 80, nullable = true)
    private String codigoExterno;

    @Column(name = "descripcion_xml", length = 255, nullable = true)
    private String descripcionXml;

    @Column(name = "descripcion_normalizada", length = 255, nullable = true)
    private String descripcionNormalizada;

    @Column(name = "ultimo_costo", precision = 18, scale = 4, nullable = true)
    private BigDecimal ultimoCosto;

    @Column(name = "veces_usado", nullable = false)
    private Integer vecesUsado = 1;

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    @PrePersist
    void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (creadoEn == null) creadoEn = now;
        if (actualizadoEn == null) actualizadoEn = now;
        if (vecesUsado == null || vecesUsado < 1) vecesUsado = 1;
        if (activo == null) activo = true;
    }

    @PreUpdate
    void preUpdate() {
        actualizadoEn = LocalDateTime.now();
    }
}
