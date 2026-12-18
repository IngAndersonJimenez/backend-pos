package com.codevision.pos.domain.repository.facturacion;

import com.codevision.pos.domain.entity.facturacion.ConfiguracionFacturacionElectronica;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConfiguracionFacturacionElectronicaRepository
        extends JpaRepository<ConfiguracionFacturacionElectronica, Long> {

    Optional<ConfiguracionFacturacionElectronica> findByEmpresa_IdEmpresa(Long empresaId);
}
