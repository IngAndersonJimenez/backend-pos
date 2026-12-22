package com.codevision.pos;

import com.codevision.pos.config.schema.TenantContext;
import com.codevision.pos.domain.repository.catalogo.MedidaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.DashboardService;
import com.codevision.pos.domain.service.PrecioProductoService;
import com.codevision.pos.domain.service.ProductoService;
import com.codevision.pos.domain.service.dto.dashboard.DashboardResumenResponse;
import com.codevision.pos.domain.service.dto.producto.ProductoRequest;
import com.codevision.pos.domain.service.dto.producto.ProductoResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class PosApplicationTests {

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ProductoService productoService;

    @Autowired
    private PrecioProductoService precioProductoService;

    @Autowired
    private MedidaRepository medidaRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void contextLoads() {
    }

    @Test
    void dashboardResumenEjecutaProyeccionesNativasYJpqlSinErroresDeConversion() {
        TenantContext.setCurrentTenant("supermarketpos_v2");
        try {
            usuarioRepository.findAll().stream()
                    .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                    .findFirst()
                    .ifPresent(actor -> {
                        DashboardResumenResponse resumen = dashboardService.resumen(7, actor.getIdUsuario());
                        assertThat(resumen).isNotNull();
                        assertThat(resumen.diasPeriodo()).isEqualTo(7);
                        assertThat(resumen.serieVentas()).hasSize(7);
                        assertThat(resumen.productosPorReponer()).isNotNull();
                        assertThat(resumen.ventasPorCategoria()).isNotNull();
                        assertThat(resumen.rentabilidadPeriodo()).isNotNull();
                    });
        } finally {
            TenantContext.clear();
        }
    }

    @Test
    void actualizarProductoNombreYPrecioRespetaUkProductoPrecioVigenteEnMysql() {
        TenantContext.setCurrentTenant("supermarketpos_v2");
        try {
            transactionTemplate.executeWithoutResult(status -> {
                status.setRollbackOnly();
                Long medidaId = medidaRepository.findAll().stream()
                        .filter(m -> Boolean.TRUE.equals(m.getActivo()))
                        .findFirst()
                        .orElseThrow()
                        .getIdMedida();

                String sku = "TEST-UPD-" + System.nanoTime();
                ProductoResponse creado = productoService.crear(new ProductoRequest(
                        sku, "Leche Prueba Original", "Leche Prueba Original",
                        null, null, null, medidaId, false, false, null, true,
                        new BigDecimal("6250"), new BigDecimal("5000"), "Inicial",
                        List.of(), List.of(), List.of()), null);

                // 1. Cambiar solo nombre (mismo precio y costo con distinta escala): no duplica historial
                ProductoResponse renombrado = productoService.actualizar(creado.id(), new ProductoRequest(
                        sku, "Leche Prueba Renombrada", "Leche Prueba Renombrada",
                        null, null, null, medidaId, false, false, null, true,
                        new BigDecimal("6250"), new BigDecimal("5000"), null,
                        List.of(), List.of(), List.of()), null);
                assertThat(renombrado.descripcion()).isEqualTo("Leche Prueba Renombrada");
                assertThat(precioProductoService.historial(creado.id())).hasSize(1);

                // 2. Cambiar precio de venta: cierra el anterior con flush antes de insertar el nuevo vigente
                ProductoResponse precioActualizado = productoService.actualizar(creado.id(), new ProductoRequest(
                        sku, "Leche Prueba Renombrada", "Leche Prueba Renombrada",
                        null, null, null, medidaId, false, false, null, true,
                        new BigDecimal("6500"), new BigDecimal("5000"), "Alza proveedor",
                        List.of(), List.of(), List.of()), null);
                assertThat(precioActualizado.precioVenta()).isEqualByComparingTo("6500");
                assertThat(precioProductoService.historial(creado.id())).hasSize(2);
            });
        } finally {
            TenantContext.clear();
        }
    }
}
