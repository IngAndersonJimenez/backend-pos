package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Bodega;
import com.codevision.pos.domain.entity.organizacion.Sucursal;
import com.codevision.pos.domain.repository.organizacion.BodegaRepository;
import com.codevision.pos.domain.repository.organizacion.SucursalRepository;
import com.codevision.pos.domain.service.dto.organizacion.BodegaRequest;
import com.codevision.pos.domain.service.dto.organizacion.BodegaResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional
public class BodegaService {
    private static final String TIPO_PREDETERMINADO = "VENTA";

    private final BodegaRepository bodegas;
    private final SucursalRepository sucursales;

    public BodegaService(BodegaRepository bodegas, SucursalRepository sucursales) {
        this.bodegas = bodegas;
        this.sucursales = sucursales;
    }

    public BodegaResponse crear(BodegaRequest request) {
        validar(request);
        Sucursal sucursal = sucursal(request.sucursalId());
        String codigo = requerido(request.codigo(), "código", 30);
        if (bodegas.existsBySucursal_IdSucursalAndCodigo(sucursal.getIdSucursal(), codigo)) {
            throw new IllegalArgumentException("Ya existe una bodega con ese código en la sucursal");
        }

        Bodega bodega = new Bodega();
        bodega.setSucursal(sucursal);
        bodega.setCodigo(codigo);
        bodega.setNombre(requerido(request.nombre(), "nombre", 120));
        bodega.setTipo(tipo(request.tipo()));
        bodega.setActivo(true);
        return respuesta(bodegas.save(bodega));
    }

    @Transactional(readOnly = true)
    public BodegaResponse consultar(Long id) {
        Bodega bodega = bodegas.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe bodega " + id));
        return respuesta(bodega);
    }

    @Transactional(readOnly = true)
    public List<BodegaResponse> listarPorSucursal(Long sucursalId) {
        if (sucursalId == null || sucursalId <= 0) {
            throw new IllegalArgumentException("El id de sucursal es obligatorio y debe ser positivo");
        }
        if (!sucursales.existsById(sucursalId)) {
            throw new NoSuchElementException("No existe sucursal " + sucursalId);
        }
        return bodegas.findAllBySucursal_IdSucursalOrderByNombreAsc(sucursalId).stream()
                .map(this::respuesta)
                .toList();
    }

    public BodegaResponse actualizar(Long id, BodegaRequest request) {
        validar(request);
        Sucursal sucursal = sucursal(request.sucursalId());
        Bodega bodega = bodegas.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe bodega " + id));
        String codigo = requerido(request.codigo(), "código", 30);
        if (bodegas.existsBySucursal_IdSucursalAndCodigoAndIdBodegaNot(sucursal.getIdSucursal(), codigo, id)) {
            throw new IllegalArgumentException("Ya existe una bodega con ese código en la sucursal");
        }

        bodega.setSucursal(sucursal);
        bodega.setCodigo(codigo);
        bodega.setNombre(requerido(request.nombre(), "nombre", 120));
        bodega.setTipo(tipo(request.tipo()));
        return respuesta(bodegas.save(bodega));
    }

    public BodegaResponse cambiarEstado(Long id, boolean activo) {
        Bodega bodega = bodegas.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe bodega " + id));
        bodega.setActivo(activo);
        return respuesta(bodegas.save(bodega));
    }

    private Sucursal sucursal(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("El id de sucursal es obligatorio y debe ser positivo");
        }
        return sucursales.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No existe sucursal " + id));
    }

    private void validar(BodegaRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Los datos de la bodega son obligatorios");
        }
    }

    private String requerido(String value, String campo, int maximo) {
        if (value == null || value.isBlank() || value.trim().length() > maximo) {
            throw new IllegalArgumentException(campo + " es obligatorio (máximo " + maximo + " caracteres)");
        }
        return value.trim();
    }

    private String tipo(String value) {
        return value == null || value.isBlank() ? TIPO_PREDETERMINADO : requerido(value, "tipo", 30);
    }

    private BodegaResponse respuesta(Bodega bodega) {
        return new BodegaResponse(bodega.getIdBodega(), bodega.getSucursal().getIdSucursal(), bodega.getCodigo(),
                bodega.getNombre(), bodega.getTipo(), Boolean.TRUE.equals(bodega.getActivo()));
    }
}
