package com.tienda.inventario.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.form.ProveedorForm;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.model.Proveedor;
import com.tienda.inventario.repository.ProveedorRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class ProveedorService {

	private final ProveedorRepository proveedorRepository;

	@Transactional(readOnly = true)
	public List<Proveedor> listar() {
		return proveedorRepository.findAllByOrderByNombreAsc();
	}

	@Transactional(readOnly = true)
	public Proveedor obtener(Long id) {
		return proveedorRepository.findById(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("El proveedor no existe."));
	}

	public Proveedor crear(ProveedorForm form) {
		Proveedor proveedor = new Proveedor();
		copiar(form, proveedor);
		return proveedorRepository.save(proveedor);
	}

	public Proveedor actualizar(Long id, ProveedorForm form) {
		Proveedor proveedor = obtener(id);
		copiar(form, proveedor);
		return proveedor;
	}

	public Proveedor cambiarEstado(Long id, boolean activo) {
		Proveedor proveedor = obtener(id);
		proveedor.setActivo(activo);
		return proveedor;
	}

	private static void copiar(ProveedorForm form, Proveedor proveedor) {
		proveedor.setNombre(form.getNombre().trim());
		proveedor.setDocumento(textoOpcional(form.getDocumento()));
		proveedor.setTelefono(textoOpcional(form.getTelefono()));
		proveedor.setContacto(textoOpcional(form.getContacto()));
	}

	private static String textoOpcional(String valor) {
		return valor == null || valor.isBlank() ? null : valor.trim();
	}

}
