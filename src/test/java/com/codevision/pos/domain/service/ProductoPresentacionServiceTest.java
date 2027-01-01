package com.codevision.pos.domain.service;

import com.codevision.pos.domain.service.dto.producto.PresentacionRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductoPresentacionServiceTest {

    @Test
    void aceptaDescuentoVolumenHastaLaMitadDelMargen() {
        // costo = 2307, precio = 3076 => margen = 25.00%, tope = 12.50%
        List<PresentacionRequest> reqs = List.of(
                new PresentacionRequest("SIXPACK", 1L, new BigDecimal("6"), new BigDecimal("2.56"), true, true, true),
                new PresentacionRequest("BANDEJA X24", 1L, new BigDecimal("24"), new BigDecimal("12.50"), true, true, true)
        );
        assertThatCode(() -> ProductoPresentacionService.validarTopesDescuentoVolumen(
                reqs, new BigDecimal("3076"), new BigDecimal("2307"))).doesNotThrowAnyException();
    }

    @Test
    void rechazaDescuentoVolumenSuperiorALaMitadDelMargen() {
        // costo = 2307, precio = 3076 => margen = 25.00%, tope = 12.50%
        List<PresentacionRequest> reqs = List.of(
                new PresentacionRequest("BANDEJA X24", 1L, new BigDecimal("24"), new BigDecimal("13.00"), true, true, true)
        );
        assertThatThrownBy(() -> ProductoPresentacionService.validarTopesDescuentoVolumen(
                reqs, new BigDecimal("3076"), new BigDecimal("2307")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("12.50%");
    }

    @Test
    void rechazaDescuentoVolumenSiNoHayCostoRegistrado() {
        List<PresentacionRequest> reqs = List.of(
                new PresentacionRequest("SIXPACK", 1L, new BigDecimal("6"), new BigDecimal("2.00"), true, true, true)
        );
        assertThatThrownBy(() -> ProductoPresentacionService.validarTopesDescuentoVolumen(
                reqs, new BigDecimal("3076"), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("costo sin IVA");
    }
}
