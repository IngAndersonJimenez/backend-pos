package com.codevision.pos.domain.service.dto.facturacion;

public record ConfiguracionFacturacionRequest(
        String proveedor,
        String ambiente,
        String urlApi,
        String usuarioApi,
        String claveApi,
        String prefijoDefecto,
        String ciudadDefecto,
        String codigoMunicipioDefecto,
        String notaDefecto,
        Boolean habilitado,
        Boolean envioAutomatico) {
}
