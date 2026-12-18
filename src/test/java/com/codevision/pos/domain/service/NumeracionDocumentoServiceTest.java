package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.NumeracionDocumento;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.organizacion.NumeracionDocumentoRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.organizacion.NumeracionDocumentoRequest;
import com.codevision.pos.domain.service.dto.organizacion.NumeracionDocumentoResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NumeracionDocumentoServiceTest {

    @Mock private NumeracionDocumentoRepository numeraciones;
    @Mock private SucursalRepository sucursales;
    @Mock private UsuarioRepository usuarios;

    private NumeracionDocumentoService service;

    @BeforeEach
    void setUp() {
        service = new NumeracionDocumentoService(numeraciones, sucursales, usuarios);
    }

    @Test
    void siguienteConsecutivoIncrementaNumeracionExistenteConPrefijo() {
        Sucursal sucursal = sucursal(10L, 1L, "SUC1", "Principal");

        NumeracionDocumento num = new NumeracionDocumento();
        num.setIdNumeracion(1L);
        num.setSucursal(sucursal);
        num.setTipoDocumento("POS");
        num.setPrefijo("POS-");
        num.setNumeroInicial(100L);
        num.setNumeroFinal(500L);
        num.setConsecutivoActual(105L);
        num.setActivo(true);

        when(numeraciones.findFirstActiveForUpdate(10L, "POS")).thenReturn(Optional.of(num));

        String consecutivo = service.siguienteConsecutivo(sucursal, "pos");

        assertThat(consecutivo).isEqualTo("POS-106");
        assertThat(num.getConsecutivoActual()).isEqualTo(106L);
        verify(numeraciones).save(num);
    }

    @Test
    void siguienteConsecutivoCreaNumeracionPorDefectoSiNoExiste() {
        Sucursal sucursal = sucursal(10L, 1L, "SUC1", "Principal");

        when(numeraciones.findFirstActiveForUpdate(10L, "POS")).thenReturn(Optional.empty());
        when(numeraciones.saveAndFlush(any(NumeracionDocumento.class))).thenAnswer(inv -> inv.getArgument(0));

        String consecutivo = service.siguienteConsecutivo(sucursal, null);

        assertThat(consecutivo).isEqualTo("SUC1-1");
        ArgumentCaptor<NumeracionDocumento> captor = ArgumentCaptor.forClass(NumeracionDocumento.class);
        verify(numeraciones).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getPrefijo()).isEqualTo("SUC1-");
    }

    @Test
    void siguienteConsecutivoRechazaCuandoRangoEstaAgotadoOVencido() {
        Sucursal sucursal = sucursal(10L, 1L, "SUC1", "Principal");

        NumeracionDocumento agotada = new NumeracionDocumento();
        agotada.setSucursal(sucursal);
        agotada.setTipoDocumento("POS");
        agotada.setPrefijo("POS-");
        agotada.setNumeroInicial(1L);
        agotada.setNumeroFinal(10L);
        agotada.setConsecutivoActual(10L);
        agotada.setActivo(true);

        when(numeraciones.findFirstActiveForUpdate(10L, "POS")).thenReturn(Optional.of(agotada));

        assertThatThrownBy(() -> service.siguienteConsecutivo(sucursal, "POS"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("agotó el rango");

        agotada.setNumeroFinal(100L);
        agotada.setFechaFinVigencia(LocalDate.now().minusDays(1));

        assertThatThrownBy(() -> service.siguienteConsecutivo(sucursal, "POS"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expiró");
    }

    @Test
    void crearYActualizarValidaResolucionConsecutivoYUnicaActivaPorTipo() {
        Usuario actor = actor(5L, 1L);
        Sucursal suc = sucursal(10L, 1L, "SUC1", "Principal");

        when(usuarios.findById(5L)).thenReturn(Optional.of(actor));
        when(sucursales.findById(10L)).thenReturn(Optional.of(suc));
        when(numeraciones.existsBySucursal_IdSucursalAndTipoDocumentoAndPrefijo(10L, "FACTURA_ELECTRONICA", "FE"))
                .thenReturn(false);
        when(numeraciones.findFirstBySucursal_IdSucursalAndTipoDocumentoAndActivoTrue(10L, "FACTURA_ELECTRONICA"))
                .thenReturn(Optional.empty());
        when(numeraciones.save(any(NumeracionDocumento.class))).thenAnswer(inv -> {
            NumeracionDocumento n = inv.getArgument(0);
            if (n.getIdNumeracion() == null) n.setIdNumeracion(22L);
            return n;
        });

        NumeracionDocumentoRequest req = new NumeracionDocumentoRequest(
                10L, "factura_electronica", " fe ", 1000L, 5000L, 1000L,
                "18764000001234", LocalDate.now(), LocalDate.now().plusYears(1), true);
        NumeracionDocumentoResponse created = service.crear(req, 5L);

        assertThat(created.id()).isEqualTo(22L);
        assertThat(created.tipoDocumento()).isEqualTo("FACTURA_ELECTRONICA");
        assertThat(created.prefijo()).isEqualTo("FE");
        assertThat(created.proximoConsecutivo()).isEqualTo(1001L);
        assertThat(created.disponibles()).isEqualTo(4000L);
        assertThat(created.vigente()).isTrue();

        // Retroceder consecutivo actual en actualización debe rechazarse
        NumeracionDocumento existente = new NumeracionDocumento();
        existente.setIdNumeracion(22L);
        existente.setSucursal(suc);
        existente.setTipoDocumento("FACTURA_ELECTRONICA");
        existente.setPrefijo("FE");
        existente.setNumeroInicial(1000L);
        existente.setNumeroFinal(5000L);
        existente.setConsecutivoActual(1050L);
        existente.setActivo(true);
        when(numeraciones.findByIdAndEmpresa(22L, 1L)).thenReturn(Optional.of(existente));

        NumeracionDocumentoRequest retroceso = new NumeracionDocumentoRequest(
                10L, "FACTURA_ELECTRONICA", "FE", 1000L, 5000L, 1040L,
                "18764000001234", LocalDate.now(), LocalDate.now().plusYears(1), true);
        assertThatThrownBy(() -> service.actualizar(22L, retroceso, 5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("retroceder el consecutivo");
    }

    @Test
    void activarSegundaResolucionDelMismoTipoEnSucursalEsRechazado() {
        Usuario actor = actor(5L, 1L);
        Sucursal suc = sucursal(10L, 1L, "SUC1", "Principal");
        NumeracionDocumento inactiva = new NumeracionDocumento();
        inactiva.setIdNumeracion(30L); inactiva.setSucursal(suc);
        inactiva.setTipoDocumento("POS"); inactiva.setPrefijo("POS2-"); inactiva.setActivo(false);

        NumeracionDocumento activa = new NumeracionDocumento();
        activa.setIdNumeracion(31L); activa.setSucursal(suc);
        activa.setTipoDocumento("POS"); activa.setPrefijo("POS-"); activa.setActivo(true);

        when(usuarios.findById(5L)).thenReturn(Optional.of(actor));
        when(numeraciones.findByIdAndEmpresa(30L, 1L)).thenReturn(Optional.of(inactiva));
        when(numeraciones.findFirstBySucursal_IdSucursalAndTipoDocumentoAndActivoTrueAndIdNumeracionNot(10L, "POS", 30L))
                .thenReturn(Optional.of(activa));

        assertThatThrownBy(() -> service.cambiarEstado(30L, true, 5L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Ya existe una numeración activa");
    }

    private static Usuario actor(Long id, Long empresaId) {
        Empresa e = new Empresa(); e.setIdEmpresa(empresaId); e.setActivo(true);
        Usuario u = new Usuario(); u.setIdUsuario(id); u.setEmpresa(e); u.setActivo(true);
        return u;
    }

    private static Sucursal sucursal(Long id, Long empresaId, String codigo, String nombre) {
        Empresa e = new Empresa(); e.setIdEmpresa(empresaId); e.setActivo(true);
        Sucursal s = new Sucursal(); s.setIdSucursal(id); s.setEmpresa(e);
        s.setCodigo(codigo); s.setNombre(nombre); s.setActivo(true);
        return s;
    }
}
