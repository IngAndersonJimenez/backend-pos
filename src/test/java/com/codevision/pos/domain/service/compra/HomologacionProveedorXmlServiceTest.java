package com.codevision.pos.domain.service.compra;

import com.codevision.pos.domain.entity.catalogo.Producto;
import com.codevision.pos.domain.entity.organizacion.Empresa;
import com.codevision.pos.domain.entity.organizacion.Usuario;
import com.codevision.pos.domain.entity.terceros.ProductoProveedor;
import com.codevision.pos.domain.entity.terceros.ProductoProveedorAlias;
import com.codevision.pos.domain.entity.terceros.ProductoProveedorId;
import com.codevision.pos.domain.entity.terceros.Proveedor;
import com.codevision.pos.domain.repository.catalogo.ProductoCodigoBarrasRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoPresentacionRepository;
import com.codevision.pos.domain.repository.catalogo.ProductoRepository;
import com.codevision.pos.domain.repository.organizacion.UsuarioRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorAliasRepository;
import com.codevision.pos.domain.repository.terceros.ProductoProveedorRepository;
import com.codevision.pos.domain.repository.terceros.ProveedorRepository;
import com.codevision.pos.domain.service.dto.proveedor.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HomologacionProveedorXmlServiceTest {

    @Mock private ProveedorRepository proveedores;
    @Mock private ProductoRepository productos;
    @Mock private ProductoPresentacionRepository presentaciones;
    @Mock private ProductoCodigoBarrasRepository codigosBarras;
    @Mock private ProductoProveedorRepository productoProveedores;
    @Mock private ProductoProveedorAliasRepository aliasRepository;
    @Mock private UsuarioRepository usuarios;

    private HomologacionProveedorXmlService service;
    private Proveedor proveedor;
    private Producto producto;

    @BeforeEach
    void setUp() {
        service = new HomologacionProveedorXmlService(
                proveedores, productos, presentaciones, codigosBarras,
                productoProveedores, aliasRepository, usuarios);

        Empresa emp = new Empresa();
        emp.setIdEmpresa(1L);
        Usuario actor = new Usuario();
        actor.setIdUsuario(1L);
        actor.setEmpresa(emp);
        actor.setActivo(true);
        lenient().when(usuarios.findById(1L)).thenReturn(Optional.of(actor));

        proveedor = new Proveedor();
        proveedor.setIdProveedor(10L);
        proveedor.setRazonSocial("Industria Nacional de Gaseosas");
        proveedor.setActivo(true);
        lenient().when(proveedores.findById(10L)).thenReturn(Optional.of(proveedor));

        producto = new Producto();
        producto.setIdProducto(50L);
        producto.setSku("FUZE-400");
        producto.setDescripcion("Fuze Tea Durazno 400ml");
        producto.setActivo(true);
        lenient().when(productos.findById(50L)).thenReturn(Optional.of(producto));
    }

    @Test
    void aprendeEnLotePreservaConfiguracionProductoProveedorEIncrementaUso() {
        ProductoProveedor existentePp = new ProductoProveedor();
        existentePp.setIdProducto(50L);
        existentePp.setIdProveedor(10L);
        existentePp.setDiasReposicion(7);
        existentePp.setProveedorPreferido(true);
        existentePp.setActivo(true);

        when(aliasRepository.findFirstByProveedor_IdProveedorAndCodigoExternoIgnoreCaseAndActivoTrue(10L, "160186"))
                .thenReturn(Optional.empty());
        when(aliasRepository.findFirstByProveedor_IdProveedorAndDescripcionNormalizadaAndActivoTrue(
                10L, "FUZE NEGRO DURAZNO PET 400 6"))
                .thenReturn(Optional.empty());
        when(aliasRepository.save(any(ProductoProveedorAlias.class))).thenAnswer(inv -> {
            ProductoProveedorAlias a = inv.getArgument(0);
            if (a.getIdAlias() == null) a.setIdAlias(100L);
            a.setActualizadoEn(LocalDateTime.now());
            return a;
        });
        when(productoProveedores.findById(any(ProductoProveedorId.class))).thenReturn(Optional.of(existentePp));

        AprenderHomologacionesXmlRequest req = new AprenderHomologacionesXmlRequest(List.of(
                new HomologacionXmlItemRequest(50L, null, "160186", "FUZE NEGRO DURAZNO PET 400 (6)", new BigDecimal("14706"))));

        List<HomologacionXmlResponse> res = service.aprenderLote(10L, req, 1L);

        assertThat(res).hasSize(1);
        assertThat(res.get(0).codigoExterno()).isEqualTo("160186");
        assertThat(res.get(0).vecesUsado()).isEqualTo(1);
        assertThat(res.get(0).ultimoCosto()).isEqualByComparingTo("14706.0000");

        ArgumentCaptor<ProductoProveedor> ppCaptor = ArgumentCaptor.forClass(ProductoProveedor.class);
        verify(productoProveedores).save(ppCaptor.capture());
        assertThat(ppCaptor.getValue().getDiasReposicion()).isEqualTo(7);
        assertThat(ppCaptor.getValue().getProveedorPreferido()).isTrue();
        assertThat(ppCaptor.getValue().getCodigoProductoProveedor()).isEqualTo("160186");
    }

    @Test
    void sugiereEmparejamientoPorCodigoAliasYPorDescripcionNormalizadaSinCodigo() {
        ProductoProveedorAlias aliasPorCodigo = new ProductoProveedorAlias();
        aliasPorCodigo.setIdAlias(1L);
        aliasPorCodigo.setProveedor(proveedor);
        aliasPorCodigo.setProducto(producto);
        aliasPorCodigo.setCodigoExterno("160186");
        aliasPorCodigo.setDescripcionXml("FUZE NEGRO DURAZNO PET 400 (6)");
        aliasPorCodigo.setDescripcionNormalizada("FUZE NEGRO DURAZNO PET 400 6");
        aliasPorCodigo.setActivo(true);

        when(aliasRepository.findActivosConProductoPorProveedor(10L)).thenReturn(List.of(aliasPorCodigo));
        when(productoProveedores.findAllByIdProveedor(10L)).thenReturn(List.of());

        SugerirHomologacionesRequest req = new SugerirHomologacionesRequest(List.of(
                new SugerirHomologacionLineaRequest("1", "160186", null, "Cualquier otro texto"),
                new SugerirHomologacionLineaRequest("2", null, null, "  fuzé negro, durazno pet 400 (6) ")));

        List<SugerirHomologacionLineaResponse> sugerencias = service.sugerirEmparejamientos(10L, req, 1L);

        assertThat(sugerencias).hasSize(2);
        assertThat(sugerencias.get(0).productoIdSugerido()).isEqualTo(50L);
        assertThat(sugerencias.get(0).metodoEmparejamiento()).isEqualTo("ALIAS_CODIGO_PROVEEDOR");
        assertThat(sugerencias.get(1).productoIdSugerido()).isEqualTo(50L);
        assertThat(sugerencias.get(1).metodoEmparejamiento()).isEqualTo("ALIAS_DESCRIPCION_XML");
    }

    @Test
    void desactivaAliasAlEliminar() {
        ProductoProveedorAlias alias = new ProductoProveedorAlias();
        alias.setIdAlias(77L);
        alias.setProveedor(proveedor);
        alias.setProducto(producto);
        alias.setActivo(true);
        when(aliasRepository.findByIdAliasAndProveedor_IdProveedor(77L, 10L)).thenReturn(Optional.of(alias));

        service.eliminarAlias(10L, 77L, 1L);

        assertThat(alias.getActivo()).isFalse();
        verify(aliasRepository).save(alias);
    }
}
