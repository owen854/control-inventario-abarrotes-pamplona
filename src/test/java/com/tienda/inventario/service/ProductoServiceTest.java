package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tienda.inventario.dto.form.ProductoForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.model.Categoria;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.repository.CategoriaRepository;
import com.tienda.inventario.repository.ProductoRepository;
import com.tienda.inventario.repository.ProveedorRepository;

@ExtendWith(MockitoExtension.class)
class ProductoServiceTest {

	@Mock
	private ProductoRepository productoRepository;
	@Mock
	private CategoriaRepository categoriaRepository;
	@Mock
	private ProveedorRepository proveedorRepository;
	@Mock
	private InventarioService inventarioService;
	@Mock
	private LoteService loteService;

	@InjectMocks
	private ProductoService servicio;

	@Test
	void crear_convierteLosNumerosEscritosALaColombiana() {
		when(categoriaRepository.findById(4L)).thenReturn(Optional.of(categoria(4L, true)));
		when(productoRepository.save(any(Producto.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

		Producto creado = servicio.crear(form("7706", "Arroz blanco", 4L, "10,5", "4.200"));

		assertThat(creado.getCodigo()).isEqualTo("7706");
		assertThat(creado.getStockMinimo()).isEqualByComparingTo("10.5");
		assertThat(creado.getPrecioVenta()).isEqualByComparingTo("4200");
		assertThat(creado.getUnidadMedida()).isEqualTo(UnidadMedida.KG);
		assertThat(creado.isActivo()).isTrue();
	}

	@Test
	void crear_conCodigoRepetido_reportaElCampo() {
		when(productoRepository.existsByCodigo("7701")).thenReturn(true);

		assertThatThrownBy(() -> servicio.crear(form("7701", "Leche", 1L, "12", "")))
				.isInstanceOf(CampoInvalidoException.class)
				.hasMessage("Ya existe un producto con ese código.")
				.extracting("campo").isEqualTo("codigo");
		verify(productoRepository, never()).save(any());
	}

	@Test
	void crear_conCategoriaInactiva_pideElegirOtra() {
		when(categoriaRepository.findById(9L)).thenReturn(Optional.of(categoria(9L, false)));

		assertThatThrownBy(() -> servicio.crear(form("7799", "Otro", 9L, "1", null)))
				.hasMessage("Elige una categoría.")
				.extracting("campo").isEqualTo("categoriaId");
	}

	@Test
	void actualizar_conservaLaCategoriaActualAunqueEsteInactiva() {
		Categoria inactiva = categoria(9L, false);
		Producto producto = new Producto();
		producto.setId(3L);
		producto.setCategoria(inactiva);
		when(productoRepository.findById(3L)).thenReturn(Optional.of(producto));
		when(categoriaRepository.findById(9L)).thenReturn(Optional.of(inactiva));

		servicio.actualizar(3L, form("7703", "Queso campesino 500 g", 9L, "3", "12.500"));

		assertThat(producto.getNombre()).isEqualTo("Queso campesino 500 g");
		assertThat(producto.getPrecioVenta()).isEqualByComparingTo("12500");
	}

	@Test
	void formulario_muestraElStockMinimoSinCerosDeMas() {
		Producto producto = new Producto();
		producto.setCodigo("7706");
		producto.setCategoria(categoria(4L, true));
		producto.setUnidadMedida(UnidadMedida.KG);
		producto.setStockMinimo(new java.math.BigDecimal("10.50"));
		when(productoRepository.buscarConCategoriaYProveedor(6L)).thenReturn(Optional.of(producto));

		assertThat(servicio.formulario(6L).getStockMinimo()).isEqualTo("10,5");
	}

	private static ProductoForm form(String codigo, String nombre, Long categoriaId, String stock, String precio) {
		ProductoForm form = new ProductoForm();
		form.setCodigo(codigo);
		form.setNombre(nombre);
		form.setCategoriaId(categoriaId);
		form.setUnidadMedida(UnidadMedida.KG);
		form.setStockMinimo(stock);
		form.setPrecioVenta(precio);
		return form;
	}

	private static Categoria categoria(Long id, boolean activa) {
		Categoria categoria = new Categoria();
		categoria.setId(id);
		categoria.setNombre("Categoría " + id);
		categoria.setActiva(activa);
		return categoria;
	}

}
