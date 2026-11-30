package com.tienda.inventario.dto.form;

import com.tienda.inventario.model.Categoria;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CategoriaForm {

	@NotBlank(message = "El nombre es obligatorio.")
	@Size(max = 60, message = "Máximo 60 caracteres.")
	private String nombre;

	public static CategoriaForm desde(Categoria categoria) {
		CategoriaForm form = new CategoriaForm();
		form.setNombre(categoria.getNombre());
		return form;
	}

}
