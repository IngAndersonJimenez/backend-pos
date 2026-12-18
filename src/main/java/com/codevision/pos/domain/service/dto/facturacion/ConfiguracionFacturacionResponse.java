package com.codevision.pos.domain.service.dto.facturacion;

public record ConfiguracionFacturacionResponse(
        Long id,
        Long empresaId,
        String proveedor,
        String ambiente,
        String urlApi,
        String usuarioApi,
        boolean tieneClaveConfigurada,
        String prefijoDefecto,
        String ciudadDefecto,
        String codigoMunicipioDefecto,
        String notaDefecto,
        boolean habilitado,
        boolean envioAutomatico) {
}
