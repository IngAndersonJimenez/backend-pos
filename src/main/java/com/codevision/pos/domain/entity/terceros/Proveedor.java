package com.codevision.pos.domain.entity.terceros;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "proveedor")

public class Proveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_proveedor", nullable = false)
    private Long idProveedor;
    @Column(name = "tipo_documento", length = 20, nullable = true)
    private String tipoDocumento;
    @Column(name = "numero_documento", length = 30, nullable = true)
    private String numeroDocumento;
    @Column(name = "razon_social", length = 180, nullable = false)
    private String razonSocial;
    @Column(name = "nombre_comercial", length = 180, nullable = true)
    private String nombreComercial;
    @Column(name = "contacto", length = 120, nullable = true)
    private String contacto;
    @Column(name = "correo", length = 150, nullable = true)
    private String correo;
    @Column(name = "telefono", length = 40, nullable = true)
    private String telefono;
    @Column(name = "direccion", length = 220, nullable = true)
    private String direccion;
    @Column(name = "plazo_pago_dias", nullable = false)
    private Integer plazoPagoDias;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
