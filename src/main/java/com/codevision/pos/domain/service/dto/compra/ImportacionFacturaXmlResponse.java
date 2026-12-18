package com.codevision.pos.domain.service.dto.compra;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ImportacionFacturaXmlResponse(
        String nombreArchivo,
        String numeroFactura,
        LocalDate fechaEmision,
        LocalDate fechaVencimiento,
        String cufe,
        String moneda,
        String proveedorNit,
        String proveedorNombre,
        String proveedorCorreo,
        String proveedorTelefono,
        String proveedorDireccion,
        Long proveedorIdSugerido,
        String proveedorNombreSugerido,
        BigDecimal subtotalXml,
        BigDecimal descuentoXml,
        BigDecimal impuestoXml,
        BigDecimal totalXml,
        List<ImportacionFacturaLineaResponse> lineas,
        List<String> advertencias) {
}
