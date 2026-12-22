package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;
import java.util.List;

public record ProductoResponse(
        Long id,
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
        List<CodigoBarrasResponse> codigosBarras,
        List<PresentacionResponse> presentaciones,
        List<ProductoImpuestoResponse> impuestos,
        boolean esCompuesto,
        List<ProductoComponenteResponse> componentes) {

    public ProductoResponse(
            Long id,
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
            List<CodigoBarrasResponse> codigosBarras,
            List<PresentacionResponse> presentaciones,
            List<ProductoImpuestoResponse> impuestos) {
        this(id, sku, descripcion, nombreFactura, marcaId, categoriaId, agrupacionId, medidaInventarioId,
                permiteFraccion, controlaVencimiento, gramosAzucar, activo, precioVenta,
                codigosBarras, presentaciones, impuestos, false, List.of());
    }
}
