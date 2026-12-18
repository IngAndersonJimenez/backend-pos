package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.inventario.InventarioLoteRepository;
import com.codevision.pos.domain.repository.inventario.InventarioRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.repository.ventas.DetalleFacturaVentaRepository;
import com.codevision.pos.domain.repository.ventas.FacturaVentaRepository;
import com.codevision.pos.domain.service.dto.dashboard.DashboardResumenResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock private UsuarioRepository usuarios;
    @Mock private FacturaVentaRepository facturasVenta;
    @Mock private DetalleFacturaVentaRepository detallesVenta;
    @Mock private VentaPagoRepository ventaPagos;
    @Mock private CajaSesionRepository cajaSesiones;
    @Mock private InventarioRepository inventarios;
    @Mock private InventarioLoteRepository lotes;
    @Mock private CuentaPorPagarRepository cuentasPorPagar;

    @Test
    void resumenAgregaKpisRellenaDiasSinVentasYCalculaTicketPromedio() {
        Empresa empresa = new Empresa();
        empresa.setIdEmpresa(1L);
        Usuario actor = new Usuario();
        actor.setIdUsuario(10L);
        actor.setEmpresa(empresa);
        actor.setActivo(true);
        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));

        FacturaVentaRepository.ResumenVentasProjection hoyProj = new FacturaVentaRepository.ResumenVentasProjection() {
            public BigDecimal getTotal() { return new BigDecimal("100000"); }
            public Long getTransacciones() { return 3L; }
        };
        FacturaVentaRepository.ResumenVentasProjection periodoProj = new FacturaVentaRepository.ResumenVentasProjection() {
            public BigDecimal getTotal() { return new BigDecimal("350000"); }
            public Long getTransacciones() { return 10L; }
        };
        when(facturasVenta.resumirPagadasEnRango(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(hoyProj, periodoProj);

        LocalDate hoy = LocalDate.now();
        FacturaVentaRepository.VentaDiariaProjection diaHoy = new FacturaVentaRepository.VentaDiariaProjection() {
            public Date getFecha() { return Date.valueOf(hoy); }
            public BigDecimal getTotal() { return new BigDecimal("100000"); }
            public Long getTransacciones() { return 3L; }
        };
        when(facturasVenta.ventasDiariasPagadas(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(diaHoy));

        when(cajaSesiones.findAbiertasPorEmpresa(1L, "ABIERTA")).thenReturn(List.of(new CajaSesion()));
        when(inventarios.contarSinStockPorEmpresa(1L)).thenReturn(4L);
        when(lotes.contarPorVencerPorEmpresa(eq(1L), any(LocalDate.class))).thenReturn(2L);

        CuentaPorPagarRepository.ResumenProjection cxpProj = new CuentaPorPagarRepository.ResumenProjection() {
            public BigDecimal getTotalPendiente() { return new BigDecimal("500000"); }
            public BigDecimal getTotalVencido() { return new BigDecimal("120000"); }
            public Long getCuentasAbiertas() { return 2L; }
            public Long getCuentasVencidas() { return 1L; }
            public Long getProximasAVencer7Dias() { return 1L; }
        };
        when(cuentasPorPagar.resumenPorEmpresa(eq(1L), any(LocalDate.class), any(LocalDate.class))).thenReturn(cxpProj);

        when(ventaPagos.resumirConfirmadosPorEmpresaYRango(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.<Object[]>of(new Object[]{"EFECTIVO", "Efectivo", 7L, new BigDecimal("250000")}));
        when(detallesVenta.topProductosVendidos(eq(1L), any(LocalDateTime.class), any(LocalDateTime.class), any()))
                .thenReturn(List.<Object[]>of(new Object[]{1L, "7701", "Leche Entera", new BigDecimal("12"), new BigDecimal("72000")}));

        DashboardService service = new DashboardService(
                usuarios, facturasVenta, detallesVenta, ventaPagos, cajaSesiones, inventarios, lotes, cuentasPorPagar);

        DashboardResumenResponse res = service.resumen(7, 10L);

        assertThat(res.diasPeriodo()).isEqualTo(7);
        assertThat(res.ventasHoy()).isEqualByComparingTo("100000.00");
        assertThat(res.ticketPromedioHoy()).isEqualByComparingTo("33333.33");
        assertThat(res.cajasAbiertas()).isEqualTo(1L);
        assertThat(res.productosSinStock()).isEqualTo(4L);
        assertThat(res.lotesPorVencer30Dias()).isEqualTo(2L);
        assertThat(res.cuentasPorPagarVencido()).isEqualByComparingTo("120000.00");
        assertThat(res.serieVentas()).hasSize(7);
        assertThat(res.serieVentas().getLast().total()).isEqualByComparingTo("100000.00");
        assertThat(res.serieVentas().getFirst().total()).isEqualByComparingTo("0.00");
        assertThat(res.ventasPorMedioPago()).hasSize(1);
        assertThat(res.topProductos()).hasSize(1);
    }
}
