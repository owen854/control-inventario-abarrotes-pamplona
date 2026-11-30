package com.tienda.inventario.dto.vista;

import com.tienda.inventario.model.UnidadMedida;

/** Producto activo en la lista de selección de la entrada; lleva lo que el formulario necesita saber. */
public record OpcionProductoDto(Long id, String nombre, String codigo, UnidadMedida unidad, boolean perecedero,
		Long proveedorId) {
}
