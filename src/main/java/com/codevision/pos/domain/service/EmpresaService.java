package com.codevision.pos.domain.service;

import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.repository.organizacion.EmpresaRepository;
import com.codevision.pos.domain.service.dto.empresa.EmpresaRequest;
import com.codevision.pos.domain.service.dto.empresa.EmpresaResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;

@Service
@Transactional
public class EmpresaService {
    private final EmpresaRepository empresas;

    public EmpresaService(EmpresaRepository empresas) {
        this.empresas = empresas;
    }

    @Transactional(readOnly = true)
    public EmpresaResponse consultarEmpresaActual(Long idUser) {
        return respuesta(empresaActual(idUser));
    }

    public EmpresaResponse guardarEmpresaActual(EmpresaRequest request) {
        validar(request);
        Long idUser = request.idUser();
        Empresa empresa = empresas.findById(idUser).orElseGet(() -> nuevaEmpresa(idUser));
        validarDocumentoUnico(request.tipoDocumento().trim(), request.numeroDocumento().trim(), idUser);

        empresa.setTipoDocumento(request.tipoDocumento().trim());
        empresa.setNumeroDocumento(request.numeroDocumento().trim());
        empresa.setRazonSocial(request.razonSocial().trim());
        empresa.setNombreComercial(limpiar(request.nombreComercial()));
        empresa.setCorreo(limpiar(request.correo()));
        empresa.setTelefono(limpiar(request.telefono()));
        empresa.setDireccion(limpiar(request.direccion()));
        if (empresa.getCreadoEn() == null) {
            empresa.setCreadoEn(LocalDateTime.now());
            empresa.setActivo(true);
        } else {
            empresa.setActualizadoEn(LocalDateTime.now());
        }

        return respuesta(empresas.save(empresa));
    }

    private Empresa empresaActual(Long idUser) {
        if (idUser == null || idUser <= 0) {
            throw new AccessDeniedException("Se requiere un usuario autenticado");
        }
        return empresas.findById(idUser)
                .orElseThrow(() -> new NoSuchElementException("No existe la empresa asociada al usuario"));
    }

    private Empresa nuevaEmpresa(Long idUser) {
        if (idUser == null || idUser <= 0) {
            throw new AccessDeniedException("El identificador de usuario no es válido");
        }
        Empresa empresa = new Empresa();
        empresa.setIdEmpresa(idUser);
        empresa.setActivo(true);
        empresa.setCreadoEn(LocalDateTime.now());
        return empresa;
    }

    private void validar(EmpresaRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Los datos de empresa son obligatorios");
        }
        if (request.idUser() == null || request.idUser() <= 0) {
            throw new IllegalArgumentException("El idUser es obligatorio y debe ser positivo");
        }
        requerido(request.tipoDocumento(), 20, "tipo de documento");
        requerido(request.numeroDocumento(), 30, "número de documento");
        requerido(request.razonSocial(), 180, "razón social");
        maximo(request.nombreComercial(), 180, "nombre comercial");
        maximo(request.correo(), 150, "correo");
        maximo(request.telefono(), 40, "teléfono");
        maximo(request.direccion(), 220, "dirección");
    }

    private void validarDocumentoUnico(String tipoDocumento, String numeroDocumento, Long empresaId) {
        boolean duplicado = empresas.existsByTipoDocumentoAndNumeroDocumentoAndIdEmpresaNot(
                tipoDocumento, numeroDocumento, empresaId);
        if (duplicado) {
            throw new IllegalArgumentException("Ya existe una empresa con ese tipo y número de documento");
        }
    }

    private void requerido(String value, int maximo, String campo) {
        if (value == null || value.isBlank() || value.trim().length() > maximo) {
            throw new IllegalArgumentException("El campo " + campo + " es obligatorio (máximo " + maximo + " caracteres)");
        }
    }

    private void maximo(String value, int maximo, String campo) {
        if (value != null && value.length() > maximo) {
            throw new IllegalArgumentException("El campo " + campo + " supera " + maximo + " caracteres");
        }
    }

    private String limpiar(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private EmpresaResponse respuesta(Empresa empresa) {
        return new EmpresaResponse(
                empresa.getIdEmpresa(),
                empresa.getTipoDocumento(),
                empresa.getNumeroDocumento(),
                empresa.getRazonSocial(),
                empresa.getNombreComercial(),
                empresa.getCorreo(),
                empresa.getTelefono(),
                empresa.getDireccion(),
                Boolean.TRUE.equals(empresa.getActivo()),
                empresa.getCreadoEn(),
                empresa.getActualizadoEn()
        );
    }
}
