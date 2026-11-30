package com.tienda.inventario.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.form.CategoriaForm;
import com.tienda.inventario.dto.vista.CategoriaResumenDto;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.model.Categoria;
import com.tienda.inventario.repository.CategoriaRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoriaService {

	private static final String NOMBRE_REPETIDO = "Ya existe una categoría con ese nombre.";

	private final CategoriaRepository categoriaRepository;

	@Transactional(readOnly = true)
	public List<CategoriaResumenDto> listar() {
		return categoriaRepository.listarConCantidadDeProductos();
	}

	@Transactional(readOnly = true)
	public Categoria obtener(Long id) {
		return categoriaRepository.findById(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("La categoría no existe."));
	}

	public Categoria crear(CategoriaForm form) {
		String nombre = form.getNombre().trim();
		if (categoriaRepository.existsByNombreIgnoreCase(nombre)) {
			throw new CampoInvalidoException("nombre", NOMBRE_REPETIDO);
		}
		Categoria categoria = new Categoria();
		categoria.setNombre(nombre);
		return categoriaRepository.save(categoria);
	}

	public Categoria actualizar(Long id, CategoriaForm form) {
		Categoria categoria = obtener(id);
		String nombre = form.getNombre().trim();
		if (categoriaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
			throw new CampoInvalidoException("nombre", NOMBRE_REPETIDO);
		}
		categoria.setNombre(nombre);
		return categoria;
	}

	public Categoria cambiarEstado(Long id, boolean activa) {
		Categoria categoria = obtener(id);
		categoria.setActiva(activa);
		return categoria;
	}

}
