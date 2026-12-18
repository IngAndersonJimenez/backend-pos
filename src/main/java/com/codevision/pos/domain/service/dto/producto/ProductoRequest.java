package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;
import java.util.List;

public record ProductoRequest(
        String sku,
        String descripcion,
        String nombreFactura,
        Long marcaId,
        Long categoriaId,
        Long agrupacionId,
        Long medidaInventarioId,
        boolean permiteFraccion,
        boolean controlaVencimiento,
        BigDecimal gramosAzucar,
        boolean activo,
        BigDecimal precioVenta,
        BigDecimal precioCompraReferencia,
        String motivoPrecio,
        List<CodigoBarrasRequest> codigosBarras,
        List<PresentacionRequest> presentaciones,
        List<ProductoImpuestoRequest> impuestos) {
}
