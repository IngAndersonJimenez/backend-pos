package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.inventario.DetalleTransferenciaInventario;
import com.codevision.pos.domain.entity.inventario.TransferenciaInventario;
import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.inventario.DetalleTransferenciaInventarioRepository;
import com.codevision.pos.domain.repository.inventario.TransferenciaInventarioRepository;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.inventario.TransferenciaResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransferenciaInventarioServiceTest {

    @Mock private TransferenciaInventarioRepository transferencias;
    @Mock private DetalleTransferenciaInventarioRepository detalles;
    @Mock private BodegaRepository bodegas;
    @Mock private ProductoRepository productos;
    @Mock private UsuarioRepository usuarios;
    @Mock private InventarioService inventarioService;

    @Test
    void cicloCompletoDespacharYRecibirMueveInventarioAtomico() {
        Usuario actor = actor(10L, 1L);
        Bodega origen = bodega(1L, 1L, "BD1", "Principal");
        Bodega destino = bodega(2L, 1L, "BD2", "Exhibición");
        Producto prod = producto(5L, "7701", "Leche");

        TransferenciaInventario t = new TransferenciaInventario();
        t.setIdTransferencia(40L);
        t.setBodegaOrigen(origen);
        t.setBodegaDestino(destino);
        t.setEstado("BORRADOR");
        t.setUsuario(actor);

        DetalleTransferenciaInventario d = new DetalleTransferenciaInventario();
        d.setIdDetalleTransferencia(1L);
        d.setTransferencia(t);
        d.setProducto(prod);
        d.setCantidadSolicitada(new BigDecimal("12.000"));

        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(transferencias.findByIdForUpdate(40L)).thenReturn(Optional.of(t));
        when(detalles.findAllByTransferencia_IdTransferencia(40L)).thenReturn(List.of(d));

        TransferenciaInventarioService service = new TransferenciaInventarioService(
                transferencias, detalles, bodegas, productos, usuarios, inventarioService);

        // Despachar: BORRADOR -> EN_TRANSITO
        TransferenciaResponse enTransito = service.despachar(40L, 10L);
        assertThat(enTransito.estado()).isEqualTo("EN_TRANSITO");
        assertThat(d.getCantidadEnviada()).isEqualByComparingTo("12.000");
        verify(inventarioService).registrarSalidaTransferencia(
                eq(prod), eq(origen), eq(new BigDecimal("12.000")), eq(40L), eq(10L), any());

        // Recibir: EN_TRANSITO -> RECIBIDA
        TransferenciaResponse recibida = service.recibir(40L, 10L);
        assertThat(recibida.estado()).isEqualTo("RECIBIDA");
        assertThat(recibida.fechaConfirmacion()).isNotNull();
        assertThat(d.getCantidadRecibida()).isEqualByComparingTo("12.000");
        verify(inventarioService).registrarEntradaTransferencia(
                eq(prod), eq(destino), eq(new BigDecimal("12.000")), eq(40L), eq(10L), any());

        // Cancelar una transferencia ya RECIBIDA debe fallar
        assertThatThrownBy(() -> service.cancelar(40L, 10L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("RECIBIDA");
    }

    @Test
    void cancelarEnTransitoReintegraStockABodegaOrigen() {
        Usuario actor = actor(10L, 1L);
        Bodega origen = bodega(1L, 1L, "BD1", "Principal");
        Bodega destino = bodega(2L, 1L, "BD2", "Exhibición");
        Producto prod = producto(5L, "7701", "Arroz");

        TransferenciaInventario t = new TransferenciaInventario();
        t.setIdTransferencia(41L);
        t.setBodegaOrigen(origen);
        t.setBodegaDestino(destino);
        t.setEstado("EN_TRANSITO");
        t.setUsuario(actor);

        DetalleTransferenciaInventario d = new DetalleTransferenciaInventario();
        d.setIdDetalleTransferencia(2L);
        d.setTransferencia(t);
        d.setProducto(prod);
        d.setCantidadSolicitada(new BigDecimal("5.000"));
        d.setCantidadEnviada(new BigDecimal("5.000"));

        when(usuarios.findById(10L)).thenReturn(Optional.of(actor));
        when(transferencias.findByIdForUpdate(41L)).thenReturn(Optional.of(t));
        when(detalles.findAllByTransferencia_IdTransferencia(41L)).thenReturn(List.of(d));

        TransferenciaInventarioService service = new TransferenciaInventarioService(
                transferencias, detalles, bodegas, productos, usuarios, inventarioService);

        TransferenciaResponse cancelada = service.cancelar(41L, 10L);
        assertThat(cancelada.estado()).isEqualTo("CANCELADA");
        verify(inventarioService).reintegrarTransferenciaCancelada(
                eq(prod), eq(origen), eq(new BigDecimal("5.000")), eq(41L), eq(10L));
    }

    private static Usuario actor(Long id, Long empresaId) {
        Empresa e = new Empresa(); e.setIdEmpresa(empresaId); e.setActivo(true);
        Usuario u = new Usuario(); u.setIdUsuario(id); u.setEmpresa(e); u.setActivo(true);
        return u;
    }

    private static Bodega bodega(Long id, Long empresaId, String cod, String nombre) {
        Empresa e = new Empresa(); e.setIdEmpresa(empresaId);
        Sucursal s = new Sucursal(); s.setIdSucursal(1L); s.setEmpresa(e);
        Bodega b = new Bodega(); b.setIdBodega(id); b.setSucursal(s); b.setCodigo(cod); b.setNombre(nombre); b.setActivo(true);
        return b;
    }

    private static Producto producto(Long id, String sku, String desc) {
        Producto p = new Producto(); p.setIdProducto(id); p.setSku(sku); p.setDescripcion(desc); p.setActivo(true);
        return p;
    }
}
