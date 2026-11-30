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

import com.tienda.inventario.dto.form.CategoriaForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.model.Categoria;
import com.tienda.inventario.repository.CategoriaRepository;

@ExtendWith(MockitoExtension.class)
class CategoriaServiceTest {

	@Mock
	private CategoriaRepository categoriaRepository;

	@InjectMocks
	private CategoriaService servicio;

	@Test
	void crear_guardaElNombreSinEspaciosSobrantes() {
		when(categoriaRepository.existsByNombreIgnoreCase("Lácteos")).thenReturn(false);
		when(categoriaRepository.save(any(Categoria.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

		Categoria creada = servicio.crear(form("  Lácteos "));

		assertThat(creada.getNombre()).isEqualTo("Lácteos");
		assertThat(creada.isActiva()).isTrue();
	}

	@Test
	void crear_conNombreRepetido_reportaElCampo() {
		when(categoriaRepository.existsByNombreIgnoreCase("lácteos")).thenReturn(true);

		assertThatThrownBy(() -> servicio.crear(form("lácteos")))
				.isInstanceOf(CampoInvalidoException.class)
				.hasMessage("Ya existe una categoría con ese nombre.")
				.extracting("campo").isEqualTo("nombre");
		verify(categoriaRepository, never()).save(any());
	}

	@Test
	void actualizar_permiteConservarSuPropioNombre() {
		Categoria categoria = categoria(1L, "Lácteos");
		when(categoriaRepository.findById(1L)).thenReturn(Optional.of(categoria));
		when(categoriaRepository.existsByNombreIgnoreCaseAndIdNot("Lácteos y derivados", 1L)).thenReturn(false);

		servicio.actualizar(1L, form("Lácteos y derivados"));

		assertThat(categoria.getNombre()).isEqualTo("Lácteos y derivados");
	}

	@Test
	void cambiarEstado_desactivaYActiva() {
		Categoria categoria = categoria(1L, "Lácteos");
		when(categoriaRepository.findById(1L)).thenReturn(Optional.of(categoria));

		servicio.cambiarEstado(1L, false);
		assertThat(categoria.isActiva()).isFalse();

		servicio.cambiarEstado(1L, true);
		assertThat(categoria.isActiva()).isTrue();
	}

	@Test
	void obtener_inexistente_lanzaRecursoNoEncontrado() {
		when(categoriaRepository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> servicio.obtener(99L)).isInstanceOf(RecursoNoEncontradoException.class);
	}

	private static CategoriaForm form(String nombre) {
		CategoriaForm form = new CategoriaForm();
		form.setNombre(nombre);
		return form;
	}

	private static Categoria categoria(Long id, String nombre) {
		Categoria categoria = new Categoria();
		categoria.setId(id);
		categoria.setNombre(nombre);
		return categoria;
	}

}
