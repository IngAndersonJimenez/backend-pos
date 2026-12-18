package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.Cliente;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ClienteRepository;
import com.codevision.pos.domain.service.dto.cliente.ClienteRequest;
import com.codevision.pos.domain.service.dto.cliente.ClienteResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.Objects;

@Service
@Transactional
public class ClienteService {
    private final ClienteRepository clientes;
    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;

    public ClienteService(ClienteRepository clientes, EmpresaRepository empresas, UsuarioRepository usuarios) {
        this.clientes = clientes; this.empresas = empresas; this.usuarios = usuarios;
    }

    public ClienteResponse crear(ClienteRequest request, Long actorId) {
        validar(request);
        Usuario actor = usuario(actorId);
        if (request.empresaId() == null) throw new IllegalArgumentException("La empresa es obligatoria");
        autorizar(actor, request.empresaId());
        Empresa empresa = empresas.findById(request.empresaId()).orElseThrow(() -> new NoSuchElementException("No existe empresa " + request.empresaId()));
        if (!Boolean.TRUE.equals(empresa.getActivo())) throw new IllegalArgumentException("La empresa está inactiva");
        validarUnicidad(request, request.empresaId(), null);
        Cliente cliente = new Cliente(); aplicar(cliente, request, empresa, true);
        return respuesta(clientes.save(cliente));
    }

    public ClienteResponse actualizar(Long id, ClienteRequest request, Long actorId) {
        validar(request);
        Usuario actor = usuario(actorId);
        Cliente cliente = obtener(id);
        autorizar(actor, cliente.getEmpresa().getIdEmpresa());
        if (request.empresaId() != null && !Objects.equals(request.empresaId(), cliente.getEmpresa().getIdEmpresa()))
            throw new IllegalArgumentException("No se permite trasladar un cliente a otra empresa");
        validarUnicidad(request, cliente.getEmpresa().getIdEmpresa(), id);
        aplicar(cliente, request, cliente.getEmpresa(), false);
        return respuesta(cliente);
    }

    @Transactional(readOnly = true)
    public ClienteResponse consultar(Long id, Long actorId) {
        Cliente cliente = obtener(id);
        autorizar(usuario(actorId), cliente.getEmpresa().getIdEmpresa());
        return respuesta(cliente);
    }

    @Transactional(readOnly = true)
    public Page<ClienteResponse> listar(Long empresaId, Pageable pageable, Long actorId) {
        return listar(empresaId, null, null, pageable, actorId);
    }

    @Transactional(readOnly = true)
    public Page<ClienteResponse> listar(Long empresaId, String q, Boolean activo, Pageable pageable, Long actorId) {
        Usuario actor = usuario(actorId); autorizar(actor, empresaId);
        if (!empresas.existsById(empresaId)) throw new NoSuchElementException("No existe empresa " + empresaId);
        String queryNorm = (q == null || q.isBlank()) ? null : q.trim();
        if (queryNorm == null && activo == null) {
            return clientes.findAllByEmpresa_IdEmpresa(empresaId, pageable).map(this::respuesta);
        }
        return clientes.buscarPorEmpresaFiltrado(empresaId, queryNorm, activo, pageable).map(this::respuesta);
    }

    public ClienteResponse cambiarEstado(Long id, boolean activo, Long actorId) {
        Cliente cliente = obtener(id);
        autorizar(usuario(actorId), cliente.getEmpresa().getIdEmpresa());
        cliente.setActivo(activo);
        return respuesta(cliente);
    }

    private void validar(ClienteRequest r) {
        if (r == null || r.nombre() == null || r.nombre().isBlank() || r.nombre().trim().length() > 180)
            throw new IllegalArgumentException("El nombre es obligatorio (máximo 180 caracteres)");
        max(r.tipoDocumento(), 20, "tipo de documento"); max(r.numeroDocumento(), 30, "número de documento");
        max(r.correo(), 150, "correo"); max(r.telefono(), 40, "teléfono"); max(r.direccion(), 220, "dirección");
    }
    private void validarUnicidad(ClienteRequest r, Long empresaId, Long excluirId) {
        if (r.numeroDocumento() == null || r.numeroDocumento().isBlank()) return;
        boolean existe = excluirId == null
                ? clientes.existsByEmpresa_IdEmpresaAndTipoDocumentoAndNumeroDocumento(empresaId, r.tipoDocumento(), r.numeroDocumento())
                : clientes.existsByEmpresa_IdEmpresaAndTipoDocumentoAndNumeroDocumentoAndIdClienteNot(empresaId, r.tipoDocumento(), r.numeroDocumento(), excluirId);
        if (existe) throw new IllegalArgumentException("Ya existe un cliente con ese documento en la empresa");
    }
    private void aplicar(Cliente c, ClienteRequest r, Empresa empresa, boolean nuevo) {
        c.setEmpresa(empresa); c.setTipoDocumento(limpiar(r.tipoDocumento())); c.setNumeroDocumento(limpiar(r.numeroDocumento()));
        c.setNombre(r.nombre().trim()); c.setCorreo(limpiar(r.correo())); c.setTelefono(limpiar(r.telefono())); c.setDireccion(limpiar(r.direccion()));
        if (r.activo() != null) c.setActivo(r.activo()); else if (nuevo) c.setActivo(true);
    }
    private Cliente obtener(Long id) { return clientes.findById(id).orElseThrow(() -> new NoSuchElementException("No existe cliente " + id)); }
    private Usuario usuario(Long id) {
        if (id == null) throw new AccessDeniedException("Se requiere un usuario autenticado");
        Usuario u = usuarios.findById(id).orElseThrow(() -> new NoSuchElementException("No existe usuario " + id));
        if (!Boolean.TRUE.equals(u.getActivo())) throw new AccessDeniedException("El usuario está inactivo");
        return u;
    }
    private void autorizar(Usuario u, Long empresaId) {
        if (empresaId == null || !Objects.equals(u.getEmpresa().getIdEmpresa(), empresaId))
            throw new AccessDeniedException("El usuario no pertenece a la empresa solicitada");
    }
    private void max(String value, int length, String campo) {
        if (value != null && value.length() > length) throw new IllegalArgumentException("El " + campo + " supera " + length + " caracteres");
    }
    private String limpiar(String s) { return s == null || s.isBlank() ? null : s.trim(); }
    private ClienteResponse respuesta(Cliente c) {
        return new ClienteResponse(c.getIdCliente(), c.getEmpresa().getIdEmpresa(), c.getTipoDocumento(), c.getNumeroDocumento(),
                c.getNombre(), c.getCorreo(), c.getTelefono(), c.getDireccion(), Boolean.TRUE.equals(c.getActivo()));
    }
}
