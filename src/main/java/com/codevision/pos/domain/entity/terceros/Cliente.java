package com.codevision.pos.domain.entity.terceros;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "cliente")

public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cliente", nullable = false)
    private Long idCliente;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa", referencedColumnName = "id_empresa", nullable = false)
    private Empresa empresa;
    @Column(name = "tipo_documento", length = 20, nullable = true)
    private String tipoDocumento;
    @Column(name = "numero_documento", length = 30, nullable = true)
    private String numeroDocumento;
    @Column(name = "nombre", length = 180, nullable = false)
    private String nombre;
    @Column(name = "correo", length = 150, nullable = true)
    private String correo;
    @Column(name = "telefono", length = 40, nullable = true)
    private String telefono;
    @Column(name = "direccion", length = 220, nullable = true)
    private String direccion;
    @Column(name = "activo", nullable = false)
    private Boolean activo;
}
