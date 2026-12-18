package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.service.dto.organizacion.UsuarioResumenResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock private UsuarioRepository usuarios;
    @Mock private EmpresaRepository empresas;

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

        UsuarioService service = new UsuarioService(usuarios, empresas);

        List<UsuarioResumenResponse> list = service.listarPorEmpresa(1L);
        assertThat(list).hasSize(2);

        assertThatThrownBy(() -> service.cambiarEstado(1L, false, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("tu propio usuario");

        UsuarioResumenResponse inactivado = service.cambiarEstado(2L, false, 1L);
        assertThat(inactivado.activo()).isFalse();
    }
}
