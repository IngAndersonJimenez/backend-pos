package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.caja.Caja;
import com.codevision.pos.domain.entity.catalogo.Agrupacion;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.repository.caja.CajaMovimientoRepository;
import com.codevision.pos.domain.repository.caja.CajaRepository;
import com.codevision.pos.domain.repository.caja.CajaSesionRepository;
import com.codevision.pos.domain.repository.catalogo.AgrupacionRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.catalogo.AgrupacionRequest;
import com.codevision.pos.domain.service.dto.catalogo.AgrupacionResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CatalogoYOrganizacionEstadoTest {

    @Mock private AgrupacionRepository agrupaciones;
    @Mock private SucursalRepository sucursales;
    @Mock private EmpresaRepository empresas;
    @Mock private BodegaRepository bodegas;
    @Mock private CajaRepository cajas;
    @Mock private CajaSesionRepository sesiones;
    @Mock private CajaMovimientoRepository movimientos;
    @Mock private UsuarioRepository usuarios;

    @Test
    void agrupacionServiceCreaYRechazaDescripcionDuplicada() {
        AgrupacionService service = new AgrupacionService(agrupaciones);
        when(agrupaciones.existsByDescripcion("Abarrotes")).thenReturn(false);
        when(agrupaciones.save(any(Agrupacion.class))).thenAnswer(inv -> {
            Agrupacion a = inv.getArgument(0);
            a.setIdAgrupacion(5L);
            return a;
        });

        AgrupacionResponse created = service.crear(new AgrupacionRequest(" Abarrotes ", "ABR", null));
        assertThat(created.id()).isEqualTo(5L);
        assertThat(created.descripcion()).isEqualTo("Abarrotes");
        assertThat(created.activo()).isTrue();

        when(agrupaciones.existsByDescripcion("Abarrotes")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(new AgrupacionRequest("Abarrotes", "ABR", true)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ya existe una agrupación");
    }

    @Test
    void cajaServiceImpideInactivarCajaConSesionAbiertaYPermiteCuandoNoHaySesion() {
        CajaService service = new CajaService(cajas, sesiones, movimientos, usuarios, sucursales, null);
        Sucursal sucursal = new Sucursal();
        sucursal.setIdSucursal(10L); sucursal.setCodigo("S1"); sucursal.setNombre("Principal"); sucursal.setActivo(true);
        Caja caja = new Caja();
        caja.setIdCaja(3L); caja.setSucursal(sucursal); caja.setCodigo("C1"); caja.setDescripcion("Caja 1"); caja.setActiva(true);

        when(cajas.findByIdAndEmpresaForUpdate(3L, 1L)).thenReturn(Optional.of(caja));
        when(sesiones.existsByCaja_IdCajaAndEstado(3L, "ABIERTA")).thenReturn(true);

        assertThatThrownBy(() -> service.cambiarEstadoCaja(3L, 1L, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sesión abierta");

        when(sesiones.existsByCaja_IdCajaAndEstado(3L, "ABIERTA")).thenReturn(false);
        when(cajas.save(caja)).thenReturn(caja);

        var updated = service.cambiarEstadoCaja(3L, 1L, false);
        assertThat(updated.activa()).isFalse();
    }

    @Test
    void sucursalYBodegaPermitenActivarEInactivar() {
        Empresa empresa = new Empresa(); empresa.setIdEmpresa(1L); empresa.setActivo(true);
        Sucursal sucursal = new Sucursal();
        sucursal.setIdSucursal(10L); sucursal.setEmpresa(empresa); sucursal.setCodigo("S1"); sucursal.setNombre("Centro"); sucursal.setActivo(true);
        Bodega bodega = new Bodega();
        bodega.setIdBodega(20L); bodega.setSucursal(sucursal); bodega.setCodigo("B1"); bodega.setNombre("Principal"); bodega.setTipo("VENTA"); bodega.setActivo(true);

        when(empresas.findById(1L)).thenReturn(Optional.of(empresa));
        when(sucursales.findByIdAndEmpresaForUpdate(10L, 1L)).thenReturn(Optional.of(sucursal));
        when(sucursales.save(sucursal)).thenReturn(sucursal);

        SucursalService sucursalService = new SucursalService(sucursales, empresas);
        assertThat(sucursalService.cambiarEstado(10L, 1L, false).activo()).isFalse();

        when(bodegas.findById(20L)).thenReturn(Optional.of(bodega));
        when(bodegas.save(bodega)).thenReturn(bodega);

        BodegaService bodegaService = new BodegaService(bodegas, sucursales);
        assertThat(bodegaService.cambiarEstado(20L, false).activo()).isFalse();
    }
}
