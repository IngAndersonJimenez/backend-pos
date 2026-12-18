package com.codevision.pos.domain.entity.facturacion;

import com.codevision.pos.domain.entity.ventas.FacturaVenta;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "documento_electronico")
public class DocumentoElectronico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_documento_electronico", nullable = false)
    private Long idDocumentoElectronico;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_factura_venta", referencedColumnName = "id_factura_venta", nullable = false)
    private FacturaVenta facturaVenta;

    @Column(name = "tipo_documento_electronico", length = 30, nullable = false)
    private String tipoDocumentoElectronico;

    @Column(name = "proveedor", length = 40, nullable = false)
    private String proveedor;

    @Column(name = "prefijo", length = 20, nullable = false)
    private String prefijo;

    @Column(name = "numero_interno", length = 60, nullable = false)
    private String numeroInterno;

    @Column(name = "numero_documento_externo", length = 80)
    private String numeroDocumentoExterno;

    @Column(name = "tascode", length = 120)
    private String tascode;

    @Column(name = "cufe", length = 200)
    private String cufe;

    @Column(name = "estado", length = 30, nullable = false)
    private String estado;

    @Column(name = "codigo_respuesta")
    private Integer codigoRespuesta;

    @Column(name = "mensaje_respuesta", length = 500)
    private String mensajeRespuesta;

    @Column(name = "correo_destino", length = 150)
    private String correoDestino;

    @Column(name = "url_pdf", length = 500)
    private String urlPdf;

    @Column(name = "url_xml", length = 500)
    private String urlXml;

    @Column(name = "intentos", nullable = false)
    private Integer intentos;

    @Column(name = "ultimo_envio_en")
    private LocalDateTime ultimoEnvioEn;

    @Column(name = "aceptado_en")
    private LocalDateTime aceptadoEn;

    @Column(name = "payload_enviado", columnDefinition = "json")
    private String payloadEnviado;

    @Column(name = "respuesta_proveedor", columnDefinition = "json")
    private String respuestaProveedor;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en")
    private LocalDateTime actualizadoEn;
}
