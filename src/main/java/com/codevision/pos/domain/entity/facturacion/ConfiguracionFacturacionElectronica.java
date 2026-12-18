package com.codevision.pos.domain.entity.facturacion;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "configuracion_facturacion_electronica")
public class ConfiguracionFacturacionElectronica {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_configuracion_fe", nullable = false)
    private Long idConfiguracionFe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_empresa", referencedColumnName = "id_empresa", nullable = false)
    private Empresa empresa;

    @Column(name = "proveedor", length = 40, nullable = false)
    private String proveedor;

    @Column(name = "ambiente", length = 20, nullable = false)
    private String ambiente;

    @Column(name = "url_api", length = 255)
    private String urlApi;

    @Column(name = "usuario_api", length = 150)
    private String usuarioApi;

    @Column(name = "clave_api_cifrada", length = 500)
    private String claveApiCifrada;

    @Column(name = "prefijo_defecto", length = 20, nullable = false)
    private String prefijoDefecto;

    @Column(name = "ciudad_defecto", length = 100, nullable = false)
    private String ciudadDefecto;

    @Column(name = "codigo_municipio_defecto", length = 10, nullable = false)
    private String codigoMunicipioDefecto;

    @Column(name = "nota_defecto", length = 250)
    private String notaDefecto;

    @Column(name = "habilitado", nullable = false)
    private Boolean habilitado;

    @Column(name = "envio_automatico", nullable = false)
    private Boolean envioAutomatico;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;
}
