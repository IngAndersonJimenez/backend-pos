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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class UsuarioService {
    private static final String SUCURSAL_DEFAULT_CODIGO = "SUC-001";
    private static final String SUCURSAL_DEFAULT_NOMBRE = "Principal";
    private static final String BODEGA_DEFAULT_CODIGO = "BOD-001";
    private static final String BODEGA_DEFAULT_NOMBRE = "Bodega Principal";
    private static final String BODEGA_DEFAULT_TIPO = "VENTA";
    private static final String CAJA_DEFAULT_CODIGO = "CAJA-001";
    private static final String CAJA_DEFAULT_DESCRIPCION = "Caja Principal";

    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final SucursalRepository sucursales;
    private final BodegaRepository bodegas;
    private final CajaRepository cajas;

    public UsuarioService(UsuarioRepository usuarios,
                          EmpresaRepository empresas,
                          SucursalRepository sucursales,
                          BodegaRepository bodegas,
                          CajaRepository cajas) {
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.sucursales = sucursales;
        this.bodegas = bodegas;
        this.cajas = cajas;
    }

    public UsuarioSincronizacionResponse sincronizar(Long empresaId, String givenName, String familyName, String email) {
        return sincronizar(empresaId, null, givenName, familyName, email);
    }

    public UsuarioSincronizacionResponse sincronizar(Long empresaId, String keycloakUserId,
                                                     String givenName, String familyName, String email) {
        validarEmpresaId(empresaId);
        String correo = requerido(email, "correo", 150);
        String usuarioLogin = requerido(correo, "usuario login", 80);
        String nombre = nombre(givenName, familyName);
        String normalizedSub = normalizarKeycloakUserId(keycloakUserId);
        Empresa empresa = empresas.findById(empresaId)
                .orElseGet(() -> crearEmpresaInicial(empresaId, nombre, correo));
        asegurarEstructuraOperativaInicial(empresa);

        if (normalizedSub != null) {
            var porKeycloak = usuarios.findByKeycloakUserId(normalizedSub);
            if (porKeycloak.isPresent()) {
                Usuario existente = porKeycloak.get();
                if (!existente.getEmpresa().getIdEmpresa().equals(empresaId)) {
                    throw new org.springframework.security.access.AccessDeniedException(
                            "El usuario autenticado pertenece a otra empresa");
                }
                return respuesta(existente, false);
            }
        }

        return usuarios.findByEmpresa_IdEmpresaAndUsuarioLogin(empresaId, usuarioLogin)
                .map(usuario -> {
                    if (normalizedSub != null && usuario.getKeycloakUserId() == null) {
                        usuario.setKeycloakUserId(normalizedSub);
                        usuario.setActualizadoEn(LocalDateTime.now());
                        usuarios.save(usuario);
                    }
                    return respuesta(usuario, false);
                })
                .orElseGet(() -> crear(empresa, normalizedSub, nombre, correo, usuarioLogin));
    }

    private Empresa crearEmpresaInicial(Long empresaId, String nombre, String correo) {
        Empresa empresa = new Empresa();
        empresa.setIdEmpresa(empresaId);
        empresa.setTipoDocumento("PENDIENTE");
        empresa.setNumeroDocumento("PEND-" + empresaId);
        empresa.setRazonSocial(nombre);
        empresa.setNombreComercial(nombre);
        empresa.setCorreo(correo);
        empresa.setActivo(true);
        empresa.setCreadoEn(LocalDateTime.now());
        return empresas.save(empresa);
    }

    private void asegurarEstructuraOperativaInicial(Empresa empresa) {
        if (sucursales.existsByEmpresa_IdEmpresa(empresa.getIdEmpresa())) {
            return;
        }
        Sucursal sucursal = new Sucursal();
        sucursal.setEmpresa(empresa);
        sucursal.setCodigo(SUCURSAL_DEFAULT_CODIGO);
        sucursal.setNombre(SUCURSAL_DEFAULT_NOMBRE);
        sucursal.setActivo(true);
        sucursal.setCreadoEn(LocalDateTime.now());
        Sucursal guardada = sucursales.save(sucursal);

        if (!bodegas.existsBySucursal_IdSucursalAndCodigo(guardada.getIdSucursal(), BODEGA_DEFAULT_CODIGO)) {
            Bodega bodega = new Bodega();
            bodega.setSucursal(guardada);
            bodega.setCodigo(BODEGA_DEFAULT_CODIGO);
            bodega.setNombre(BODEGA_DEFAULT_NOMBRE);
            bodega.setTipo(BODEGA_DEFAULT_TIPO);
            bodega.setActivo(true);
            bodegas.save(bodega);
        }

        if (!cajas.existsBySucursal_IdSucursalAndCodigo(guardada.getIdSucursal(), CAJA_DEFAULT_CODIGO)) {
            Caja caja = new Caja();
            caja.setSucursal(guardada);
            caja.setCodigo(CAJA_DEFAULT_CODIGO);
            caja.setDescripcion(CAJA_DEFAULT_DESCRIPCION);
            caja.setActiva(true);
            cajas.save(caja);
        }
    }

    private UsuarioSincronizacionResponse crear(Empresa empresa, String keycloakUserId,
                                                String nombre, String correo, String usuarioLogin) {
        Usuario usuario = new Usuario();
        usuario.setEmpresa(empresa);
        usuario.setKeycloakUserId(keycloakUserId);
        usuario.setNombre(nombre);
        usuario.setCorreo(correo);
        usuario.setUsuarioLogin(usuarioLogin);
        usuario.setActivo(true);
        usuario.setCreadoEn(LocalDateTime.now());
        return respuesta(usuarios.save(usuario), true);
    }

    private String normalizarKeycloakUserId(String keycloakUserId) {
        if (keycloakUserId == null || keycloakUserId.isBlank()) {
            return null;
        }
        String trimmed = keycloakUserId.trim();
        if (trimmed.length() > 36) {
            throw new IllegalArgumentException("El identificador de Keycloak supera 36 caracteres");
        }
        return trimmed;
    }

    private void validarEmpresaId(Long empresaId) {
        if (empresaId == null || empresaId <= 0) {
            throw new IllegalArgumentException("El id de empresa es obligatorio y debe ser positivo");
        }
    }

    private String nombre(String givenName, String familyName) {
        String nombre = ((givenName == null ? "" : givenName.trim()) + " " +
                (familyName == null ? "" : familyName.trim())).trim();
        return requerido(nombre, "nombre", 120);
    }

    private String requerido(String value, String campo, int maximo) {
        if (value == null || value.isBlank() || value.trim().length() > maximo) {
            throw new IllegalArgumentException("El " + campo + " es obligatorio (máximo " + maximo + " caracteres)");
        }
        return value.trim();
    }

    private UsuarioSincronizacionResponse respuesta(Usuario usuario, boolean creado) {
        return new UsuarioSincronizacionResponse(usuario.getIdUsuario(), usuario.getEmpresa().getIdEmpresa(),
                usuario.getNombre(), usuario.getCorreo(), creado);
    }

    @Transactional(readOnly = true)
    public List<UsuarioResumenResponse> listarPorEmpresa(Long actorId) {
        Usuario actor = actorActivo(actorId);
        return usuarios.findAllByEmpresa_IdEmpresaOrderByNombreAsc(actor.getEmpresa().getIdEmpresa())
                .stream()
                .map(this::resumen)
                .toList();
    }

    public UsuarioResumenResponse cambiarEstado(Long usuarioId, boolean activo, Long actorId) {
        Usuario actor = actorActivo(actorId);
        if (!activo && Objects.equals(actor.getIdUsuario(), usuarioId)) {
            throw new IllegalArgumentException("No puedes inactivar tu propio usuario");
        }
        Usuario objetivo = usuarios.findById(usuarioId)
                .orElseThrow(() -> new NoSuchElementException("No existe usuario " + usuarioId));
        if (!Objects.equals(objetivo.getEmpresa().getIdEmpresa(), actor.getEmpresa().getIdEmpresa())) {
            throw new AccessDeniedException("El usuario no pertenece a tu empresa");
        }
        objetivo.setActivo(activo);
        objetivo.setActualizadoEn(LocalDateTime.now());
        return resumen(usuarios.save(objetivo));
    }

    private Usuario actorActivo(Long actorId) {
        if (actorId == null) {
            throw new AccessDeniedException("Se requiere un usuario autenticado");
        }
        Usuario u = usuarios.findById(actorId)
                .orElseThrow(() -> new NoSuchElementException("No existe usuario " + actorId));
        if (!Boolean.TRUE.equals(u.getActivo())) {
            throw new AccessDeniedException("El usuario está inactivo");
        }
        return u;
    }

    private UsuarioResumenResponse resumen(Usuario u) {
        return new UsuarioResumenResponse(
                u.getIdUsuario(),
                u.getEmpresa().getIdEmpresa(),
                u.getNombre(),
                u.getCorreo(),
                u.getUsuarioLogin(),
                Boolean.TRUE.equals(u.getActivo()),
                u.getCreadoEn()
        );
    }
}
