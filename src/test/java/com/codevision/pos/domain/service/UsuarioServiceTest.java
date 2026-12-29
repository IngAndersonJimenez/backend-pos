package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.Caja;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.caja.CajaRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.organizacion.UsuarioResumenResponse;
import com.codevision.pos.domain.service.dto.organizacion.UsuarioSincronizacionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock private UsuarioRepository usuarios;
    @Mock private EmpresaRepository empresas;
    @Mock private SucursalRepository sucursales;
    @Mock private BodegaRepository bodegas;
    @Mock private CajaRepository cajas;

    private UsuarioService service;

    @BeforeEach
    void setUp() {
        service = new UsuarioService(usuarios, empresas, sucursales, bodegas, cajas);
    }

    @Test
    void listarYCambiarEstadoImpideAutoinactivacionYPermiteGestionarCajeros() {
        Empresa empresa = new Empresa();
        empresa.setIdEmpresa(1L);

        Usuario admin = new Usuario();
        admin.setIdUsuario(1L);
        admin.setEmpresa(empresa);
        admin.setNombre("Admin Principal");
        admin.setCorreo("admin@pos.test");
        admin.setUsuarioLogin("admin@pos.test");
        admin.setActivo(true);

        Usuario cajero = new Usuario();
        cajero.setIdUsuario(2L);
        cajero.setEmpresa(empresa);
        cajero.setNombre("Cajero Turno 1");
        cajero.setCorreo("cajero1@pos.test");
        cajero.setUsuarioLogin("cajero1@pos.test");
        cajero.setActivo(true);

        when(usuarios.findById(1L)).thenReturn(Optional.of(admin));
        when(usuarios.findById(2L)).thenReturn(Optional.of(cajero));
        when(usuarios.findAllByEmpresa_IdEmpresaOrderByNombreAsc(1L)).thenReturn(List.of(admin, cajero));
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        List<UsuarioResumenResponse> list = service.listarPorEmpresa(1L);
        assertThat(list).hasSize(2);

        assertThatThrownBy(() -> service.cambiarEstado(1L, false, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tu propio usuario");

        UsuarioResumenResponse inactivado = service.cambiarEstado(2L, false, 1L);
        assertThat(inactivado.activo()).isFalse();
    }

    @Test
    void sincronizarCreaEmpresaYEstructuraInicialCuandoTenantEsNuevo() {
        when(empresas.findById(16L)).thenReturn(Optional.empty());
        when(empresas.save(any(Empresa.class))).thenAnswer(inv -> inv.getArgument(0));
        when(sucursales.existsByEmpresa_IdEmpresa(16L)).thenReturn(false);
        when(sucursales.save(any(Sucursal.class))).thenAnswer(inv -> {
            Sucursal s = inv.getArgument(0);
            s.setIdSucursal(1L);
            return s;
        });
        when(bodegas.existsBySucursal_IdSucursalAndCodigo(1L, "BOD-001")).thenReturn(false);
        when(cajas.existsBySucursal_IdSucursalAndCodigo(1L, "CAJA-001")).thenReturn(false);
        when(usuarios.findByKeycloakUserId("kc-sub-16")).thenReturn(Optional.empty());
        when(usuarios.findByEmpresa_IdEmpresaAndUsuarioLogin(16L, "nuevo@tenant.test"))
                .thenReturn(Optional.empty());
        when(usuarios.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setIdUsuario(100L);
            return u;
        });

        UsuarioSincronizacionResponse resp = service.sincronizar(
                16L, "kc-sub-16", "Anderson", "Jimenez", "nuevo@tenant.test");

        assertThat(resp.creado()).isTrue();
        assertThat(resp.empresaId()).isEqualTo(16L);
        assertThat(resp.nombre()).isEqualTo("Anderson Jimenez");
        assertThat(resp.correo()).isEqualTo("nuevo@tenant.test");
        verify(empresas).save(any(Empresa.class));

        ArgumentCaptor<Sucursal> sucursalCaptor = ArgumentCaptor.forClass(Sucursal.class);
        verify(sucursales).save(sucursalCaptor.capture());
        assertThat(sucursalCaptor.getValue().getCodigo()).isEqualTo("SUC-001");
        assertThat(sucursalCaptor.getValue().getNombre()).isEqualTo("Principal");
        assertThat(sucursalCaptor.getValue().getActivo()).isTrue();

        ArgumentCaptor<Bodega> bodegaCaptor = ArgumentCaptor.forClass(Bodega.class);
        verify(bodegas).save(bodegaCaptor.capture());
        assertThat(bodegaCaptor.getValue().getCodigo()).isEqualTo("BOD-001");
        assertThat(bodegaCaptor.getValue().getNombre()).isEqualTo("Bodega Principal");
        assertThat(bodegaCaptor.getValue().getTipo()).isEqualTo("VENTA");
        assertThat(bodegaCaptor.getValue().getActivo()).isTrue();

        ArgumentCaptor<Caja> cajaCaptor = ArgumentCaptor.forClass(Caja.class);
        verify(cajas).save(cajaCaptor.capture());
        assertThat(cajaCaptor.getValue().getCodigo()).isEqualTo("CAJA-001");
        assertThat(cajaCaptor.getValue().getDescripcion()).isEqualTo("Caja Principal");
        assertThat(cajaCaptor.getValue().getActiva()).isTrue();
    }

    @Test
    void sincronizarNoModificaEmpresaNiEstructuraSiYaExisten() {
        Empresa existente = new Empresa();
        existente.setIdEmpresa(16L);
        existente.setRazonSocial("Empresa Ya Creada S.A.S.");

        Usuario usuario = new Usuario();
        usuario.setIdUsuario(1L);
        usuario.setEmpresa(existente);
        usuario.setKeycloakUserId("kc-sub-16");
        usuario.setNombre("Anderson Jimenez");
        usuario.setCorreo("nuevo@tenant.test");
        usuario.setUsuarioLogin("nuevo@tenant.test");
        usuario.setActivo(true);

        when(empresas.findById(16L)).thenReturn(Optional.of(existente));
        when(sucursales.existsByEmpresa_IdEmpresa(16L)).thenReturn(true);
        when(usuarios.findByKeycloakUserId("kc-sub-16")).thenReturn(Optional.of(usuario));

        UsuarioSincronizacionResponse resp = service.sincronizar(
                16L, "kc-sub-16", "Anderson", "Jimenez", "nuevo@tenant.test");

        assertThat(resp.creado()).isFalse();
        assertThat(resp.empresaId()).isEqualTo(16L);
        verify(empresas, never()).save(any(Empresa.class));
        verify(sucursales, never()).save(any(Sucursal.class));
        verify(bodegas, never()).save(any(Bodega.class));
        verify(cajas, never()).save(any(Caja.class));
    }

    @Test
    void sincronizarCreaEstructuraInicialSiEmpresaExistiaSinSucursal() {
        Empresa existente = new Empresa();
        existente.setIdEmpresa(16L);
        existente.setRazonSocial("Empresa Previa S.A.S.");

        Usuario usuario = new Usuario();
        usuario.setIdUsuario(1L);
        usuario.setEmpresa(existente);
        usuario.setKeycloakUserId("kc-sub-16");
        usuario.setNombre("Anderson Jimenez");
        usuario.setCorreo("nuevo@tenant.test");
        usuario.setUsuarioLogin("nuevo@tenant.test");
        usuario.setActivo(true);

        when(empresas.findById(16L)).thenReturn(Optional.of(existente));
        when(sucursales.existsByEmpresa_IdEmpresa(16L)).thenReturn(false);
        when(sucursales.save(any(Sucursal.class))).thenAnswer(inv -> {
            Sucursal s = inv.getArgument(0);
            s.setIdSucursal(1L);
            return s;
        });
        when(bodegas.existsBySucursal_IdSucursalAndCodigo(1L, "BOD-001")).thenReturn(false);
        when(cajas.existsBySucursal_IdSucursalAndCodigo(1L, "CAJA-001")).thenReturn(false);
        when(usuarios.findByKeycloakUserId("kc-sub-16")).thenReturn(Optional.of(usuario));

        UsuarioSincronizacionResponse resp = service.sincronizar(
                16L, "kc-sub-16", "Anderson", "Jimenez", "nuevo@tenant.test");

        assertThat(resp.creado()).isFalse();
        verify(empresas, never()).save(any(Empresa.class));
        verify(sucursales).save(any(Sucursal.class));
        verify(bodegas).save(any(Bodega.class));
        verify(cajas).save(any(Caja.class));
    }
}
