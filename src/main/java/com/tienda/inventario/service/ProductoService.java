package com.tienda.inventario.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.form.ProductoForm;
import com.tienda.inventario.dto.vista.ExistenciaProductoDto;
import com.tienda.inventario.dto.vista.ProductoDetalleDto;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.model.Categoria;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.model.Proveedor;
import com.tienda.inventario.repository.CategoriaRepository;
import com.tienda.inventario.repository.ProductoRepository;
import com.tienda.inventario.repository.ProveedorRepository;

import lombok.RequiredArgsConstructor;

/** Catálogo de productos (RF-08, RF-09) y detalle con sus lotes (RF-11). */
@Service
@RequiredArgsConstructor
@Transactional
public class ProductoService {

	private final ProductoRepository productoRepository;
	private final CategoriaRepository categoriaRepository;
	private final ProveedorRepository proveedorRepository;
	private final InventarioService inventarioService;
	private final LoteService loteService;

	@Transactional(readOnly = true)
	public Page<ExistenciaProductoDto> listar(String busqueda, Long categoriaId, boolean incluirInactivos, int pagina) {
		return inventarioService.existencias(busqueda, categoriaId, incluirInactivos, pagina);
	}

	@Transactional(readOnly = true)
	public ProductoDetalleDto detalle(Long id) {
		Producto producto = productoRepository.buscarConCategoriaYProveedor(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe."));
		return new ProductoDetalleDto(producto.getId(), producto.getCodigo(), producto.getNombre(),
				producto.getCategoria().getNombre(),
				producto.getProveedor() != null ? producto.getProveedor().getNombre() : null,
				producto.getUnidadMedida(), producto.getStockMinimo(), producto.isPerecedero(),
				producto.isAltaRotacion(), producto.getPrecioVenta(), producto.isActivo(),
				inventarioService.existenciaProducto(id), loteService.lotesConExistencia(id),
				loteService.lotesSinExistencia(id));
	}

	@Transactional(readOnly = true)
	public ProductoForm formulario(Long id) {
		return ProductoForm.desde(productoRepository.buscarConCategoriaYProveedor(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe.")));
	}

	@Transactional(readOnly = true)
	public List<Categoria> categorias() {
		return categoriaRepository.findAllByOrderByNombreAsc();
	}

	/** Categorías que se pueden elegir: las activas y, al editar, la que ya tiene el producto. */
	@Transactional(readOnly = true)
	public List<Categoria> categoriasParaFormulario(Long categoriaActualId) {
		return categoriaRepository.findAllByOrderByNombreAsc().stream()
				.filter(categoria -> categoria.isActiva() || categoria.getId().equals(categoriaActualId))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<Proveedor> proveedoresParaFormulario(Long proveedorActualId) {
		return proveedorRepository.findAllByOrderByNombreAsc().stream()
				.filter(proveedor -> proveedor.isActivo() || proveedor.getId().equals(proveedorActualId))
				.toList();
	}

	public Producto crear(ProductoForm form) {
		String codigo = form.getCodigo().trim();
		if (productoRepository.existsByCodigo(codigo)) {
			throw new CampoInvalidoException("codigo", "Ya existe un producto con ese código.");
		}
		Producto producto = new Producto();
		producto.setCodigo(codigo);
		copiar(form, producto, null, null);
		return productoRepository.save(producto);
	}

	public Producto actualizar(Long id, ProductoForm form) {
		Producto producto = productoRepository.findById(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe."));
		String codigo = form.getCodigo().trim();
		if (productoRepository.existsByCodigoAndIdNot(codigo, id)) {
			throw new CampoInvalidoException("codigo", "Ya existe un producto con ese código.");
		}
		producto.setCodigo(codigo);
		copiar(form, producto, producto.getCategoria().getId(),
				producto.getProveedor() != null ? producto.getProveedor().getId() : null);
		return producto;
	}

	public Producto cambiarEstado(Long id, boolean activo) {
		Producto producto = productoRepository.findById(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("El producto no existe."));
		producto.setActivo(activo);
		return producto;
	}

	private void copiar(ProductoForm form, Producto producto, Long categoriaActualId, Long proveedorActualId) {
		Categoria categoria = categoriaRepository.findById(form.getCategoriaId())
				.filter(c -> c.isActiva() || c.getId().equals(categoriaActualId))
				.orElseThrow(() -> new CampoInvalidoException("categoriaId", "Elige una categoría."));
		Proveedor proveedor = null;
		if (form.getProveedorId() != null) {
			proveedor = proveedorRepository.findById(form.getProveedorId())
					.filter(p -> p.isActivo() || p.getId().equals(proveedorActualId))
					.orElseThrow(() -> new CampoInvalidoException("proveedorId", "Elige un proveedor activo."));
		}
		producto.setNombre(form.getNombre().trim());
		producto.setCategoria(categoria);
		producto.setProveedor(proveedor);
		producto.setUnidadMedida(form.getUnidadMedida());
		producto.setStockMinimo(form.stockMinimoDecimal());
		producto.setPrecioVenta(form.precioVentaEntero());
		producto.setPerecedero(form.isPerecedero());
		producto.setAltaRotacion(form.isAltaRotacion());
	}

}
