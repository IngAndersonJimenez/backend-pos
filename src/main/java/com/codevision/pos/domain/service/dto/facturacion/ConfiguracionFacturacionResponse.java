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
        boolean envioAutomatico,
        Long facturasLimite,
        Long facturasEmitidas,
        Long facturasDisponibles,
        String origenConfiguracion,
        boolean bloqueadoPorDemo) {

    public ConfiguracionFacturacionResponse(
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
            boolean envioAutomatico,
            Long facturasLimite,
            Long facturasEmitidas,
            Long facturasDisponibles,
            String origenConfiguracion) {
        this(id, empresaId, proveedor, ambiente, urlApi, usuarioApi, tieneClaveConfigurada,
                prefijoDefecto, ciudadDefecto, codigoMunicipioDefecto, notaDefecto, habilitado,
                envioAutomatico, facturasLimite, facturasEmitidas, facturasDisponibles,
                origenConfiguracion, false);
    }

    public ConfiguracionFacturacionResponse(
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
        this(id, empresaId, proveedor, ambiente, urlApi, usuarioApi, tieneClaveConfigurada,
                prefijoDefecto, ciudadDefecto, codigoMunicipioDefecto, notaDefecto, habilitado,
                envioAutomatico, null, null, null, "CONFIGURACION_EMPRESA", false);
    }
}
