package com.codevision.pos.domain.service.dto.producto;

import java.math.BigDecimal;

public record PresentacionRequest(String nombre, Long medidaId, BigDecimal factorABase,
                                  BigDecimal descuentoVolumenPct,
                                  boolean permiteCompra, boolean permiteVenta, boolean activo) {
    public PresentacionRequest(String nombre, Long medidaId, BigDecimal factorABase,
                               boolean permiteCompra, boolean permiteVenta, boolean activo) {
        this(nombre, medidaId, factorABase, BigDecimal.ZERO, permiteCompra, permiteVenta, activo);
    }
}
