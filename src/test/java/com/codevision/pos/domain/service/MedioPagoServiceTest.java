package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.pagos.MedioPago;
import com.codevision.pos.domain.repository.pagos.MedioPagoRepository;
import com.codevision.pos.domain.service.dto.pago.MedioPagoRequest;
import com.codevision.pos.domain.service.dto.pago.MedioPagoResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MedioPagoServiceTest {

    @Mock
    private MedioPagoRepository medios;

    @Test
    void crearNormalizaCodigoYRechazaDuplicado() {
        MedioPagoService service = new MedioPagoService(medios);
        when(medios.existsByCodigoIgnoreCase("NEQUI")).thenReturn(false);
        when(medios.save(any(MedioPago.class))).thenAnswer(inv -> {
            MedioPago m = inv.getArgument(0);
            m.setIdMedioPago(8L);
            return m;
        });

        MedioPagoResponse created = service.crear(new MedioPagoRequest(" nequi ", " Nequi QR ", true, null));
        assertThat(created.id()).isEqualTo(8L);
        assertThat(created.codigo()).isEqualTo("NEQUI");
        assertThat(created.descripcion()).isEqualTo("Nequi QR");
        assertThat(created.requiereReferencia()).isTrue();
        assertThat(created.activo()).isTrue();

        when(medios.existsByCodigoIgnoreCase("NEQUI")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(new MedioPagoRequest("nequi", "Duplicado", false, true)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NEQUI");
    }

    @Test
    void listarMantieneCompatibilidadDeActivosYPermiteFiltrarConInactivos() {
        MedioPagoService service = new MedioPagoService(medios);
        MedioPago efectivo = medio(1L, "EFECTIVO", "Efectivo", false, true);
        MedioPago inactivo = medio(9L, "CHEQUE", "Cheque", true, false);
        PageRequest pageable = PageRequest.of(0, 10);

        when(medios.findAllByActivoTrue(pageable)).thenReturn(new PageImpl<>(List.of(efectivo)));
        Page<MedioPagoResponse> soloActivos = service.listar(null, null, false, pageable);
        assertThat(soloActivos.getContent()).hasSize(1);
        verify(medios).findAllByActivoTrue(pageable);

        when(medios.buscarFiltrado("che", null, pageable)).thenReturn(new PageImpl<>(List.of(inactivo)));
        Page<MedioPagoResponse> conInactivos = service.listar(" che ", null, true, pageable);
        assertThat(conInactivos.getContent()).hasSize(1);
        assertThat(conInactivos.getContent().getFirst().activo()).isFalse();
        verify(medios).buscarFiltrado("che", null, pageable);
    }

    @Test
    void cambiarEstadoPermiteDesactivarYReactivar() {
        MedioPagoService service = new MedioPagoService(medios);
        MedioPago qr = medio(5L, "QR", "Pago QR", true, true);
        when(medios.findById(5L)).thenReturn(Optional.of(qr));

        MedioPagoResponse inactivado = service.cambiarEstado(5L, false);
        assertThat(inactivado.activo()).isFalse();

        MedioPagoResponse reactivado = service.cambiarEstado(5L, true);
        assertThat(reactivado.activo()).isTrue();
    }

    private static MedioPago medio(Long id, String codigo, String descripcion, boolean ref, boolean activo) {
        MedioPago m = new MedioPago();
        m.setIdMedioPago(id);
        m.setCodigo(codigo);
        m.setDescripcion(descripcion);
        m.setRequiereReferencia(ref);
        m.setActivo(activo);
        return m;
    }
}
