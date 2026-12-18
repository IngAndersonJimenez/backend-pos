package com.codevision.pos.domain.repository.facturacion;

import com.codevision.pos.domain.entity.facturacion.DocumentoElectronico;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DocumentoElectronicoRepository extends JpaRepository<DocumentoElectronico, Long> {

    Optional<DocumentoElectronico> findByFacturaVenta_IdFacturaVentaAndTipoDocumentoElectronico(
            Long facturaVentaId, String tipoDocumentoElectronico);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DocumentoElectronico d join fetch d.facturaVenta f join fetch f.sucursal s join fetch s.empresa where d.idDocumentoElectronico = :id")
    Optional<DocumentoElectronico> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select d from DocumentoElectronico d
            join fetch d.facturaVenta f
            where f.sucursal.empresa.idEmpresa = :empresaId
              and (:estado is null or d.estado = :estado)
              and (:q is null or lower(f.consecutivo) like lower(concat('%', :q, '%'))
                   or lower(coalesce(d.numeroDocumentoExterno, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(d.tascode, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(d.cufe, '')) like lower(concat('%', :q, '%'))
                   or lower(coalesce(f.nombreClienteSnapshot, '')) like lower(concat('%', :q, '%')))
            order by d.creadoEn desc, d.idDocumentoElectronico desc
            """)
    Page<DocumentoElectronico> buscarPorEmpresa(@Param("empresaId") Long empresaId,
                                                @Param("estado") String estado,
                                                @Param("q") String q,
                                                Pageable pageable);
}
