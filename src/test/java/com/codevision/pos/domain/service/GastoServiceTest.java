package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.CajaMovimiento;
import com.codevision.pos.domain.entity.caja.CajaSesion;
import com.codevision.pos.domain.entity.gastos.CategoriaGasto;
import com.codevision.pos.domain.entity.gastos.Gasto;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.repository.caja.CajaMovimientoRepository;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.gastos.CategoriaGastoRepository;
import com.codevision.pos.domain.repository.gastos.GastoRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.caja.MovimientoCajaResponse;
import com.codevision.pos.domain.service.dto.gastos.AnularGastoRequest;
import com.codevision.pos.domain.service.dto.gastos.GastoRequest;
import com.codevision.pos.domain.service.dto.gastos.GastoResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GastoServiceTest {

    @Mock private GastoRepository gastos;
    @Mock private CategoriaGastoRepository categorias;
    @Mock private SucursalRepository sucursales;
    @Mock private MedioPagoRepository mediosPago;
    @Mock private ProveedorRepository proveedores;
    @Mock private CajaSesionRepository cajaSesiones;
    @Mock private CajaMovimientoRepository cajaMovimientos;
    @Mock private UsuarioRepository usuarios;
    @Mock private CajaService cajaService;

    private GastoService service;
    private Empresa empresa;
    private Usuario actor;
    private Sucursal sucursal;
    private CategoriaGasto categoria;
    private MedioPago efectivo;

    @BeforeEach
    void setUp() {
        service = new GastoService(
                gastos, categorias, sucursales, mediosPago, proveedores,
                cajaSesiones, cajaMovimientos, usuarios, cajaService);

        empresa = new Empresa();
        empresa.setIdEmpresa(1L);

        actor = new Usuario();
        actor.setIdUsuario(10L);
        actor.setNombre("Admin POS");
        actor.setEmpresa(empresa);
        actor.setActivo(true);

        sucursal = new Sucursal();
        sucursal.setIdSucursal(1L);
        sucursal.setNombre("Sede Principal");
        sucursal.setEmpresa(empresa);
        sucursal.setActivo(true);

        categoria = new CategoriaGasto();
        categoria.setIdCategoriaGasto(2L);
        categoria.setCodigo("SERVICIOS");
        categoria.setNombre("Servicios públicos");
        categoria.setActivo(true);

        efectivo = new MedioPago();
        efectivo.setIdMedioPago(1L);
        efectivo.setCodigo("EFECTIVO");
        efectivo.setDescripcion("Efectivo");
        efectivo.setActivo(true);
    }

    @Test
    void crearGastoDesdeCajaAbiertaRegistraEgresoVinculado() {
        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(sucursales.findById(1L)).thenReturn(Optional.of(sucursal));
        when(categorias.findById(2L)).thenReturn(Optional.of(categoria));
        when(mediosPago.findById(1L)).thenReturn(Optional.of(efectivo));

        when(gastos.save(any(Gasto.class))).thenAnswer(inv -> {
            Gasto g = inv.getArgument(0);
            if (g.getIdGasto() == null) g.setIdGasto(99L);
            return g;
        });

        CajaSesion sesion = new CajaSesion();
        sesion.setIdCajaSesion(5L);
        sesion.setEstado("ABIERTA");
        CajaMovimiento movEntity = new CajaMovimiento();
        movEntity.setIdCajaMovimiento(77L);

        when(cajaService.registrarMovimientoVinculado(
                eq(5L), eq("EGRESO"), any(), eq(new BigDecimal("45000.00")),
                eq("GASTO"), eq(99L), eq("REC-01"), eq(10L)))
                .thenReturn(new MovimientoCajaResponse(
                        77L, 5L, "EGRESO", "Gasto: Pago recibo agua", new BigDecimal("45000.00"),
                        "SALIDA", "REC-01", "GASTO", 99L, LocalDateTime.now()));
        when(cajaSesiones.findById(5L)).thenReturn(Optional.of(sesion));
        when(cajaMovimientos.findById(77L)).thenReturn(Optional.of(movEntity));

        GastoRequest req = new GastoRequest(
                1L, 2L, 1L, null, LocalDate.of(2026, 12, 21),
                "Pago recibo agua", "Acueducto", "REC-01",
                new BigDecimal("45000"), "CAJA_SESION", 5L, "Mes diciembre");

        GastoResponse resp = service.crear(req, 10L);

        assertThat(resp.id()).isEqualTo(99L);
        assertThat(resp.origenFondos()).isEqualTo("CAJA_SESION");
        assertThat(resp.cajaSesionId()).isEqualTo(5L);
        assertThat(resp.cajaMovimientoId()).isEqualTo(77L);
        assertThat(resp.monto()).isEqualByComparingTo("45000.00");
        assertThat(resp.estado()).isEqualTo("REGISTRADO");
    }

    @Test
    void actualizarMontoDeGastoDeCajaCerradaLanzaConflicto() {
        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(sucursales.findById(1L)).thenReturn(Optional.of(sucursal));

        CajaSesion sesionCerrada = new CajaSesion();
        sesionCerrada.setIdCajaSesion(5L);
        sesionCerrada.setEstado("CERRADA");

        Gasto existente = new Gasto();
        existente.setIdGasto(99L);
        existente.setEmpresa(empresa);
        existente.setSucursal(sucursal);
        existente.setCategoriaGasto(categoria);
        existente.setMedioPago(efectivo);
        existente.setCajaSesion(sesionCerrada);
        existente.setFechaGasto(LocalDate.of(2026, 12, 20));
        existente.setConcepto("Pago luz");
        existente.setMonto(new BigDecimal("80000.00"));
        existente.setOrigenFondos("CAJA_SESION");
        existente.setEstado("REGISTRADO");
        when(gastos.findByIdForUpdate(99L)).thenReturn(Optional.of(existente));

        GastoRequest req = new GastoRequest(
                1L, 2L, 1L, null, LocalDate.of(2026, 12, 20),
                "Pago luz corregido", "Enel", "FAC-99",
                new BigDecimal("95000"), "CAJA_SESION", 5L, null);

        assertThatThrownBy(() -> service.actualizar(99L, req, 10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ya fue cerrada");
    }

    @Test
    void anularGastoDeCajaAbiertaReversaEfectivoEnCaja() {
        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));

        CajaSesion sesionAbierta = new CajaSesion();
        sesionAbierta.setIdCajaSesion(5L);
        sesionAbierta.setEstado("ABIERTA");

        Gasto existente = new Gasto();
        existente.setIdGasto(99L);
        existente.setEmpresa(empresa);
        existente.setSucursal(sucursal);
        existente.setCategoriaGasto(categoria);
        existente.setMedioPago(efectivo);
        existente.setCajaSesion(sesionAbierta);
        existente.setFechaGasto(LocalDate.of(2026, 12, 21));
        existente.setConcepto("Pago domicilio");
        existente.setNumeroSoporte("DOM-1");
        existente.setMonto(new BigDecimal("15000.00"));
        existente.setOrigenFondos("CAJA_SESION");
        existente.setEstado("REGISTRADO");
        when(gastos.findByIdForUpdate(99L)).thenReturn(Optional.of(existente));
        when(gastos.save(any(Gasto.class))).thenAnswer(inv -> inv.getArgument(0));

        GastoResponse anulado = service.anular(99L, new AnularGastoRequest("Error de digitación"), 10L);

        assertThat(anulado.estado()).isEqualTo("ANULADO");
        assertThat(anulado.motivoAnulacion()).isEqualTo("Error de digitación");
        verify(cajaService).registrarMovimientoVinculado(
                eq(5L), eq("INGRESO"), any(), eq(new BigDecimal("15000.00")),
                eq("ANULACION_GASTO"), eq(99L), eq("DOM-1"), eq(10L));
    }
}
