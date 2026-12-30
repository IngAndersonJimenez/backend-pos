package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.Caja;
import com.codevision.pos.domain.entity.caja.CajaMovimiento;
import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.caja.CajaMovimientoRepository;
import com.codevision.pos.domain.repository.caja.CajaRepository;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.VentaPagoRepository;
import com.codevision.pos.domain.service.dto.caja.AperturaCajaRequest;
import com.codevision.pos.domain.service.dto.caja.CajaSesionResponse;
import com.codevision.pos.domain.service.dto.caja.CierreCajaRequest;
import com.codevision.pos.domain.service.dto.caja.MovimientoCajaRequest;
import com.codevision.pos.domain.service.dto.caja.ResumenSesionCajaResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CajaServiceTest {

    @Mock private CajaRepository cajas;
    @Mock private CajaSesionRepository sesiones;
    @Mock private CajaMovimientoRepository movimientos;
    @Mock private UsuarioRepository usuarios;
    @Mock private SucursalRepository sucursales;
    @Mock private VentaPagoRepository pagosVenta;

    private CajaService service;

    @BeforeEach
    void setUp() {
        service = new CajaService(cajas, sesiones, movimientos, usuarios, sucursales, pagosVenta);
    }

    @Test
    void abrirSesionPersisteCajaSesionYMovimientoApertura() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Caja caja = new Caja(); caja.setIdCaja(1L); caja.setSucursal(sucursal); caja.setCodigo("SUC005"); caja.setActiva(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(cajas.findByIdForUpdate(1L)).thenReturn(Optional.of(caja));
        when(sesiones.findFirstByCaja_IdCajaAndEstadoOrderByFechaAperturaDesc(1L, "ABIERTA")).thenReturn(Optional.empty());
        when(sesiones.findAbiertasPorUsuario(1L, "ABIERTA")).thenReturn(List.of());
        when(sesiones.saveAndFlush(any(CajaSesion.class))).thenAnswer(inv -> {
            CajaSesion s = inv.getArgument(0);
            s.setIdCajaSesion(2L);
            return s;
        });

        CajaSesionResponse res = service.abrirSesion(new AperturaCajaRequest(1L, new BigDecimal("50000")), 1L);

        assertThat(res.id()).isEqualTo(2L);
        assertThat(res.estado()).isEqualTo("ABIERTA");
        assertThat(res.requiereCierreAnterior()).isFalse();
        assertThat(res.saldoInicial()).isEqualByComparingTo("50000.00");

        ArgumentCaptor<CajaMovimiento> movCaptor = ArgumentCaptor.forClass(CajaMovimiento.class);
        verify(movimientos).save(movCaptor.capture());
        assertThat(movCaptor.getValue().getTipo()).isEqualTo("APERTURA");
        assertThat(movCaptor.getValue().getValor()).isEqualByComparingTo("50000.00");
    }

    @Test
    void abrirSesionRechazaSiCajaTieneSesionPendienteDeDiaAnterior() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Caja caja = new Caja(); caja.setIdCaja(1L); caja.setSucursal(sucursal); caja.setCodigo("SUC005"); caja.setActiva(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        CajaSesion ayer = new CajaSesion();
        ayer.setIdCajaSesion(9L);
        ayer.setCaja(caja);
        ayer.setEstado("ABIERTA");
        ayer.setFechaApertura(LocalDateTime.now().minusDays(1));

        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(cajas.findByIdForUpdate(1L)).thenReturn(Optional.of(caja));
        when(sesiones.findFirstByCaja_IdCajaAndEstadoOrderByFechaAperturaDesc(1L, "ABIERTA")).thenReturn(Optional.of(ayer));

        assertThatThrownBy(() -> service.abrirSesion(new AperturaCajaRequest(1L, BigDecimal.TEN), 1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("pendiente de cierre")
                .hasMessageContaining("día anterior");
    }

    @Test
    void abrirSesionRechazaSiUsuarioTieneOtraCajaAbiertaDeDiaAnterior() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Caja caja1 = new Caja(); caja1.setIdCaja(1L); caja1.setSucursal(sucursal); caja1.setCodigo("CAJA-01"); caja1.setActiva(true);
        Caja caja2 = new Caja(); caja2.setIdCaja(2L); caja2.setSucursal(sucursal); caja2.setCodigo("CAJA-02"); caja2.setActiva(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        CajaSesion ayerCaja1 = new CajaSesion();
        ayerCaja1.setIdCajaSesion(9L);
        ayerCaja1.setCaja(caja1);
        ayerCaja1.setEstado("ABIERTA");
        ayerCaja1.setFechaApertura(LocalDateTime.now().minusDays(1));

        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(cajas.findByIdForUpdate(2L)).thenReturn(Optional.of(caja2));
        when(sesiones.findFirstByCaja_IdCajaAndEstadoOrderByFechaAperturaDesc(2L, "ABIERTA")).thenReturn(Optional.empty());
        when(sesiones.findAbiertasPorUsuario(1L, "ABIERTA")).thenReturn(List.of(ayerCaja1));

        assertThatThrownBy(() -> service.abrirSesion(new AperturaCajaRequest(2L, BigDecimal.TEN), 1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CAJA-01")
                .hasMessageContaining("día anterior");
    }

    @Test
    void abrirSesionRechazaSiUsuarioYaTieneOtraCajaAbiertaHoy() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Caja caja1 = new Caja(); caja1.setIdCaja(1L); caja1.setSucursal(sucursal); caja1.setCodigo("CAJA-01"); caja1.setActiva(true);
        Caja caja2 = new Caja(); caja2.setIdCaja(2L); caja2.setSucursal(sucursal); caja2.setCodigo("CAJA-02"); caja2.setActiva(true);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        CajaSesion hoyCaja1 = new CajaSesion();
        hoyCaja1.setIdCajaSesion(10L);
        hoyCaja1.setCaja(caja1);
        hoyCaja1.setEstado("ABIERTA");
        hoyCaja1.setFechaApertura(LocalDateTime.now());

        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(cajas.findByIdForUpdate(2L)).thenReturn(Optional.of(caja2));
        when(sesiones.findFirstByCaja_IdCajaAndEstadoOrderByFechaAperturaDesc(2L, "ABIERTA")).thenReturn(Optional.empty());
        when(sesiones.findAbiertasPorUsuario(1L, "ABIERTA")).thenReturn(List.of(hoyCaja1));

        assertThatThrownBy(() -> service.abrirSesion(new AperturaCajaRequest(2L, BigDecimal.TEN), 1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CAJA-01")
                .hasMessageContaining("cerrarla");
    }

    @Test
    void consultarSesionAbiertaActualDevuelveSesionActivaYMarcaRequiereCierreAnterior() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Caja caja = new Caja(); caja.setIdCaja(1L); caja.setSucursal(sucursal); caja.setCodigo("CAJA-01");
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        CajaSesion sesion = new CajaSesion();
        sesion.setIdCajaSesion(2L);
        sesion.setCaja(caja);
        sesion.setSaldoInicial(new BigDecimal("50000.00"));
        sesion.setEstado("ABIERTA");
        sesion.setFechaApertura(LocalDateTime.now().minusDays(1));

        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(sesiones.findAbiertasPorUsuario(1L, "ABIERTA")).thenReturn(List.of(sesion));

        CajaSesionResponse response = service.consultarSesionAbiertaActual(1L);

        assertThat(response.id()).isEqualTo(2L);
        assertThat(response.estado()).isEqualTo("ABIERTA");
        assertThat(response.requiereCierreAnterior()).isTrue();
    }

    @Test
    void consultarSesionAbiertaActualNoUsaFallbackDeEmpresa() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Usuario usuario = new Usuario(); usuario.setIdUsuario(2L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        when(usuarios.findById(2L)).thenReturn(Optional.of(usuario));
        when(sesiones.findAbiertasPorUsuario(2L, "ABIERTA")).thenReturn(List.of());

        assertThatThrownBy(() -> service.consultarSesionAbiertaActual(2L))
                .isInstanceOf(java.util.NoSuchElementException.class)
                .hasMessageContaining("No hay una sesión de caja abierta actualmente");
        verify(sesiones, never()).findAbiertasPorEmpresa(any(), any());
    }

    @Test
    void registrarMovimientoRechazaSesionDeDiaAnteriorPeroCierreSiEstaPermitido() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Caja caja = new Caja(); caja.setIdCaja(1L); caja.setSucursal(sucursal); caja.setCodigo("SUC005");
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        CajaSesion sesionAyer = new CajaSesion();
        sesionAyer.setIdCajaSesion(1L);
        sesionAyer.setCaja(caja);
        sesionAyer.setSaldoInicial(new BigDecimal("40000.00"));
        sesionAyer.setEstado("ABIERTA");
        sesionAyer.setFechaApertura(LocalDateTime.now().minusDays(1));

        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(sesiones.findByIdForUpdate(1L)).thenReturn(Optional.of(sesionAyer));

        // Movimientos bloqueados hasta cerrar
        assertThatThrownBy(() -> service.registrarMovimiento(1L,
                new MovimientoCajaRequest("INGRESO", "Base extra", new BigDecimal("1000"), null), 1L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cierre del día anterior");

        // Cierre del día anterior SÍ está permitido
        when(movimientos.calcularNetoSesion(1L)).thenReturn(new BigDecimal("17850.00"));
        when(sesiones.saveAndFlush(sesionAyer)).thenReturn(sesionAyer);

        CajaSesionResponse closed = service.cerrarSesion(1L, new CierreCajaRequest(new BigDecimal("58000.00")), 1L);

        assertThat(closed.estado()).isEqualTo("CERRADA");
        assertThat(closed.requiereCierreAnterior()).isFalse();
        assertThat(closed.efectivoEsperado()).isEqualByComparingTo("57850.00");
        assertThat(closed.efectivoContado()).isEqualByComparingTo("58000.00");
        assertThat(closed.diferencia()).isEqualByComparingTo("150.00");

        ArgumentCaptor<CajaMovimiento> movCaptor = ArgumentCaptor.forClass(CajaMovimiento.class);
        verify(movimientos).save(movCaptor.capture());
        assertThat(movCaptor.getValue().getTipo()).isEqualTo("CIERRE");
        assertThat(movCaptor.getValue().getValor()).isEqualByComparingTo("58000.00");
    }

    @Test
    void resumirSesionAgrupaPagosPorMedioYCalculaEfectivoEsperado() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L);
        Sucursal sucursal = new Sucursal(); sucursal.setIdSucursal(1L); sucursal.setEmpresa(empresa);
        Caja caja = new Caja(); caja.setIdCaja(1L); caja.setSucursal(sucursal); caja.setCodigo("CAJA-01");
        Usuario usuario = new Usuario(); usuario.setIdUsuario(1L); usuario.setEmpresa(empresa); usuario.setActivo(true);

        CajaSesion sesion = new CajaSesion();
        sesion.setIdCajaSesion(7L);
        sesion.setCaja(caja);
        sesion.setSaldoInicial(new BigDecimal("50000.00"));
        sesion.setEstado("ABIERTA");
        sesion.setFechaApertura(LocalDateTime.now());

        when(usuarios.findById(1L)).thenReturn(Optional.of(usuario));
        when(sesiones.findById(7L)).thenReturn(Optional.of(sesion));
        when(movimientos.calcularNetoSesion(7L)).thenReturn(new BigDecimal("25000.00"));
        when(pagosVenta.resumirConfirmadosPorSesion(7L)).thenReturn(List.of(
                new Object[]{"EFECTIVO", "Efectivo", 3L, new BigDecimal("25000.00")},
                new Object[]{"TARJETA_DEBITO", "Tarjeta débito", 2L, new BigDecimal("40000.00")}
        ));
        when(pagosVenta.contarVentasPagadasPorSesion(7L)).thenReturn(4L);

        ResumenSesionCajaResponse resumen = service.resumirSesion(7L, 1L);

        assertThat(resumen.efectivoEsperado()).isEqualByComparingTo("75000.00");
        assertThat(resumen.totalVentasPagadas()).isEqualByComparingTo("65000.00");
        assertThat(resumen.cantidadVentasPagadas()).isEqualTo(4L);
        assertThat(resumen.pagosPorMedio()).hasSize(2);
        assertThat(resumen.pagosPorMedio().get(0).codigo()).isEqualTo("EFECTIVO");
        assertThat(resumen.pagosPorMedio().get(1).total()).isEqualByComparingTo("40000.00");
    }
}
