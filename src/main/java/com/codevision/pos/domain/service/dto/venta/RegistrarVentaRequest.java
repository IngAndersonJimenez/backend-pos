package com.codevision.pos.domain.service.dto.venta;

import java.util.List;

public record RegistrarVentaRequest(
        Long empresaId,
        Long sucursalId,
        Long bodegaId,
        Long clienteId,
        String consecutivo,
        String tipoDocumento,
        String numeroDocumentoCliente,
        String nombreClienteSnapshot,
        Long usuarioId,
        Long cajaSesionId,
        List<VentaLineaRequest> lineas,
        List<VentaPagoRequest> pagos,
        String idempotencyKey) {

    public RegistrarVentaRequest(
            Long empresaId,
            Long sucursalId,
            Long bodegaId,
            Long clienteId,
            String consecutivo,
            String tipoDocumento,
            String numeroDocumentoCliente,
            String nombreClienteSnapshot,
            Long usuarioId,
            Long cajaSesionId,
            List<VentaLineaRequest> lineas,
            List<VentaPagoRequest> pagos) {
        this(empresaId, sucursalId, bodegaId, clienteId, consecutivo, tipoDocumento,
                numeroDocumentoCliente, nombreClienteSnapshot, usuarioId, cajaSesionId, lineas, pagos, null);
    }
}
