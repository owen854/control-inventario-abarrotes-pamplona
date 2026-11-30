package com.tienda.inventario.dto.form;

import com.tienda.inventario.model.Proveedor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ProveedorForm {

	@NotBlank(message = "El nombre es obligatorio.")
	@Size(max = 120, message = "Máximo 120 caracteres.")
	private String nombre;

	@Size(max = 30, message = "Máximo 30 caracteres.")
	private String documento;

	@Size(max = 30, message = "Máximo 30 caracteres.")
	private String telefono;

	@Size(max = 120, message = "Máximo 120 caracteres.")
	private String contacto;

	public static ProveedorForm desde(Proveedor proveedor) {
		ProveedorForm form = new ProveedorForm();
		form.setNombre(proveedor.getNombre());
		form.setDocumento(proveedor.getDocumento());
		form.setTelefono(proveedor.getTelefono());
		form.setContacto(proveedor.getContacto());
		return form;
	}

}
