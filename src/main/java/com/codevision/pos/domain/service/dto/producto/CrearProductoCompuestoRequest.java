package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;
import java.util.List;

public record CrearProductoCompuestoRequest(
        String sku,
        String descripcion,
        String nombreFactura,
        Long marcaId,
        Long categoriaId,
        Long agrupacionId,
        Long medidaInventarioId,
        BigDecimal precioVenta,
        String motivoPrecio,
        Long bodegaId,
        BigDecimal cantidadInicial,
        String observacionArmado,
        List<CodigoBarrasRequest> codigosBarras,
        List<ProductoImpuestoRequest> impuestos,
        List<ProductoComponenteRequest> componentes) {
}
