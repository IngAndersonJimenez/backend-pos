package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.compras.FacturaCompra;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.pagos.CuentaPorPagar;
import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.entity.pagos.PagoCompra;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.pagos.CuentaPorPagarRepository;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.repository.pagos.PagoCompraRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.cuenta.CuentaPorPagarResponse;
import com.codevision.pos.domain.service.dto.cuenta.CuentaPorPagarResumenResponse;
import com.codevision.pos.domain.service.dto.pagocompra.PagoCompraResponse;
import com.codevision.pos.domain.service.dto.pagocompra.RegistrarPagoCompraRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CuentaPorPagarYPagoCompraServiceTest {

    @Mock private CuentaPorPagarRepository cuentas;
    @Mock private ProveedorRepository proveedores;
    @Mock private PagoCompraRepository pagos;
    @Mock private MedioPagoRepository medios;
    @Mock private UsuarioRepository usuarios;

    @Test
    void cuentaPorPagarServiceListaFiltradoYCalculaResumen() {
        Usuario actor = actor(10L, 1L);
        CuentaPorPagar vencida = cuenta(50L, 1L, "FV-001", new BigDecimal("500000.00"), new BigDecimal("200000.00"),
                LocalDate.now().minusDays(3), "PENDIENTE");

        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(cuentas.buscarFiltrado(eq(1L), eq(null), eq("VENCIDA"), eq("fv"), any(LocalDate.class), any()))
                .thenReturn(new PageImpl<>(List.of(vencida)));

        CuentaPorPagarService service = new CuentaPorPagarService(cuentas, proveedores, usuarios);
        Page<CuentaPorPagarResponse> page = service.listar(null, "vencida", " fv ", PageRequest.of(0, 10), 10L);
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().getFirst().estado()).isEqualTo("VENCIDA");

        CuentaPorPagarRepository.ResumenProjection proj = new CuentaPorPagarRepository.ResumenProjection() {
            public BigDecimal getTotalPendiente() { return new BigDecimal("750000"); }
            public BigDecimal getTotalVencido() { return new BigDecimal("200000"); }
            public Long getCuentasAbiertas() { return 3L; }
            public Long getCuentasVencidas() { return 1L; }
            public Long getProximasAVencer7Dias() { return 2L; }
        };
        when(cuentas.resumenPorEmpresa(eq(1L), any(LocalDate.class), any(LocalDate.class))).thenReturn(proj);

        CuentaPorPagarResumenResponse resumen = service.resumen(10L);
        assertThat(resumen.totalPendiente()).isEqualByComparingTo("750000.00");
        assertThat(resumen.totalVencido()).isEqualByComparingTo("200000.00");
        assertThat(resumen.cuentasAbiertas()).isEqualTo(3L);
        assertThat(resumen.cuentasVencidas()).isEqualTo(1L);
        assertThat(resumen.proximasAVencer7Dias()).isEqualTo(2L);
    }

    @Test
    void pagoCompraServiceRegistraAbonoValidaReferenciaYReversa() {
        Usuario actor = actor(10L, 1L);
        CuentaPorPagar cxp = cuenta(50L, 1L, "FV-002", new BigDecimal("100000.00"), new BigDecimal("100000.00"),
                LocalDate.now().plusDays(10), "PENDIENTE");
        MedioPago transferencia = new MedioPago();
        transferencia.setIdMedioPago(4L);
        transferencia.setCodigo("TRANSFERENCIA");
        transferencia.setDescripcion("Transferencia");
        transferencia.setRequiereReferencia(true);
        transferencia.setActivo(true);

        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(cuentas.findByIdForUpdate(50L)).thenReturn(Optional.of(cxp));
        when(medios.findById(4L)).thenReturn(Optional.of(transferencia));
        when(pagos.save(any(PagoCompra.class))).thenAnswer(inv -> {
            PagoCompra p = inv.getArgument(0);
            p.setIdPagoCompra(99L);
            return p;
        });

        PagoCompraService service = new PagoCompraService(pagos, cuentas, medios, usuarios);

        assertThatThrownBy(() -> service.registrar(
                new RegistrarPagoCompraRequest(50L, 4L, new BigDecimal("40000"), "   "), 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("requiere referencia");

        PagoCompraResponse pagado = service.registrar(
                new RegistrarPagoCompraRequest(50L, 4L, new BigDecimal("100000"), "COMP-778"), 10L);
        assertThat(pagado.id()).isEqualTo(99L);
        assertThat(pagado.estado()).isEqualTo("CONFIRMADO");
        assertThat(cxp.getSaldoPendiente()).isEqualByComparingTo("0.00");
        assertThat(cxp.getEstado()).isEqualTo("PAGADA");

        PagoCompra pagoEntity = new PagoCompra();
        pagoEntity.setIdPagoCompra(99L);
        pagoEntity.setCuentaPorPagar(cxp);
        pagoEntity.setMedioPago(transferencia);
        pagoEntity.setValorPagado(new BigDecimal("100000.00"));
        pagoEntity.setEstado("CONFIRMADO");
        pagoEntity.setUsuario(actor);
        when(pagos.findByIdForUpdate(99L)).thenReturn(Optional.of(pagoEntity));

        PagoCompraResponse reversado = service.reversar(99L, 10L);
        assertThat(reversado.estado()).isEqualTo("REVERSADO");
        assertThat(cxp.getSaldoPendiente()).isEqualByComparingTo("100000.00");
        assertThat(cxp.getEstado()).isEqualTo("PENDIENTE");
    }

    private static Usuario actor(Long idUsuario, Long idEmpresa) {
        Empresa e = new Empresa();
        e.setIdEmpresa(idEmpresa);
        e.setActivo(true);
        Usuario u = new Usuario();
        u.setIdUsuario(idUsuario);
        u.setEmpresa(e);
        u.setActivo(true);
        return u;
    }

    private static CuentaPorPagar cuenta(Long id, Long idEmpresa, String numeroFactura, BigDecimal original,
                                         BigDecimal saldo, LocalDate vencimiento, String estado) {
        Empresa e = new Empresa();
        e.setIdEmpresa(idEmpresa);
        Proveedor p = new Proveedor();
        p.setIdProveedor(7L);
        p.setRazonSocial("Distribuidora Central");
        FacturaCompra f = new FacturaCompra();
        f.setIdFacturaCompra(33L);
        f.setEmpresa(e);
        f.setProveedor(p);
        f.setNumeroFactura(numeroFactura);
        CuentaPorPagar c = new CuentaPorPagar();
        c.setIdCuentaPorPagar(id);
        c.setFacturaCompra(f);
        c.setFechaEmision(LocalDate.now().minusDays(20));
        c.setFechaVencimiento(vencimiento);
        c.setValorOriginal(original);
        c.setSaldoPendiente(saldo);
        c.setEstado(estado);
        return c;
    }
}
