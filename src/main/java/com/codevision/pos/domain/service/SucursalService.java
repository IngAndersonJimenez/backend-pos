package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.service.dto.organizacion.SucursalDisponibleResponse;
import com.codevision.pos.domain.service.dto.organizacion.SucursalRequest;
import com.codevision.pos.domain.service.dto.organizacion.SucursalResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;

@Service
@Transactional
public class SucursalService {
    private final SucursalRepository sucursales;
    private final EmpresaRepository empresas;

    public SucursalService(SucursalRepository sucursales, EmpresaRepository empresas) {
        this.sucursales = sucursales;
        this.empresas = empresas;
    }

    public Page<SucursalDisponibleResponse> listarDisponibles(Pageable pageable, String termino, Long empresaId) {
        validarEmpresaId(empresaId);
        String filtro = filtro(termino);
        return sucursales.buscarActivasPorEmpresa(empresaId, filtro, pageable)
                .map(sucursal -> new SucursalDisponibleResponse(sucursal.getIdSucursal(), sucursal.getCodigo(),
                        sucursal.getNombre(), Boolean.TRUE.equals(sucursal.getActivo())));
    }

    @Transactional(readOnly = true)
    public Page<SucursalResponse> listar(Pageable pageable, String termino, Long empresaId) {
        validarEmpresaId(empresaId);
        return sucursales.buscarPorEmpresa(empresaId, filtro(termino), pageable)
                .map(this::respuesta);
    }

    @Transactional(readOnly = true)
    public SucursalResponse consultar(Long id) {
        Sucursal sucursal = sucursales.findWithEmpresaById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + id));
        return respuesta(sucursal);
    }

    @Transactional(readOnly = true)
    public SucursalResponse consultar(Long id, Long empresaId) {
        validarEmpresaId(empresaId);
        Sucursal sucursal = sucursales.findByIdSucursalAndEmpresa_IdEmpresa(id, empresaId)
                .orElseThrow(() -> new NoSuchElementException("No existe la sucursal " + id + " para la empresa " + empresaId));
        return respuesta(sucursal);
    }

    public SucursalResponse crear(SucursalRequest request, Long empresaId) {
        validar(request);
        validarEmpresaId(empresaId);
        Empresa empresa = empresaActiva(empresaId);
        String codigo = requerido(request.codigo(), "código", 30);
        String nombre = requerido(request.nombre(), "nombre", 120);
        if (sucursales.existsByEmpresa_IdEmpresaAndCodigo(empresaId, codigo))
            throw new IllegalArgumentException("Ya existe una sucursal con ese código en la empresa");

        Sucursal sucursal = new Sucursal();
        sucursal.setEmpresa(empresa);
        sucursal.setCodigo(codigo);
        sucursal.setNombre(nombre);
        sucursal.setDireccion(opcional(request.direccion(), "dirección", 220));
        sucursal.setTelefono(opcional(request.telefono(), "teléfono", 40));
        sucursal.setCiudad(opcional(request.ciudad(), "ciudad", 100));
        sucursal.setActivo(true);
        sucursal.setCreadoEn(LocalDateTime.now());
        return respuesta(sucursales.save(sucursal));
    }

    public SucursalResponse actualizar(Long id, Long empresaId, SucursalRequest request) {
        validar(request);
        validarEmpresaId(empresaId);
        empresaActiva(empresaId);
        Sucursal sucursal = sucursales.findByIdAndEmpresaForUpdate(id, empresaId)
                .orElseThrow(() -> new NoSuchElementException("No existe la sucursal " + id + " para la empresa " + empresaId));
        String codigo = requerido(request.codigo(), "código", 30);
        String nombre = requerido(request.nombre(), "nombre", 120);
        if (sucursales.existsByEmpresa_IdEmpresaAndCodigoAndIdSucursalNot(empresaId, codigo, id))
            throw new IllegalArgumentException("Ya existe una sucursal con ese código en la empresa");

        sucursal.setCodigo(codigo);
        sucursal.setNombre(nombre);
        sucursal.setDireccion(opcional(request.direccion(), "dirección", 220));
        sucursal.setTelefono(opcional(request.telefono(), "teléfono", 40));
        sucursal.setCiudad(opcional(request.ciudad(), "ciudad", 100));
        sucursal.setActualizadoEn(LocalDateTime.now());
        return respuesta(sucursal);
    }

    public SucursalResponse cambiarEstado(Long id, Long empresaId, boolean activo) {
        validarEmpresaId(empresaId);
        empresaActiva(empresaId);
        Sucursal sucursal = sucursales.findByIdAndEmpresaForUpdate(id, empresaId)
                .orElseThrow(() -> new NoSuchElementException("No existe la sucursal " + id + " para la empresa " + empresaId));
        sucursal.setActivo(activo);
        sucursal.setActualizadoEn(LocalDateTime.now());
        return respuesta(sucursales.save(sucursal));
    }

    private Empresa empresaActiva(Long empresaId) {
        Empresa empresa = empresas.findById(empresaId)
                .orElseThrow(() -> new NoSuchElementException("No existe empresa " + empresaId));
        if (!Boolean.TRUE.equals(empresa.getActivo()))
            throw new IllegalArgumentException("La empresa está inactiva");
        return empresa;
    }

    private void validarEmpresaId(Long empresaId) {
        if (empresaId == null || empresaId <= 0)
            throw new IllegalArgumentException("El id de empresa es obligatorio y debe ser positivo");
    }

    private void validar(SucursalRequest request) {
        if (request == null) throw new IllegalArgumentException("Los datos de la sucursal son obligatorios");
    }

    private String requerido(String value, String campo, int max) {
        if (value == null || value.isBlank() || value.trim().length() > max)
            throw new IllegalArgumentException(campo + " es obligatorio (máximo " + max + " caracteres)");
        return value.trim();
    }

    private String opcional(String value, String campo, int max) {
        if (value == null || value.isBlank()) return null;
        if (value.trim().length() > max) throw new IllegalArgumentException(campo + " supera " + max + " caracteres");
        return value.trim();
    }

    private String filtro(String termino) {
        return termino == null || termino.isBlank() ? null : "%" + termino.trim().toLowerCase() + "%";
    }

    private SucursalResponse respuesta(Sucursal s) {
        return new SucursalResponse(s.getIdSucursal(), s.getCodigo(), s.getNombre(), s.getDireccion(),
                s.getTelefono(), s.getCiudad(), Boolean.TRUE.equals(s.getActivo()));
    }
}
