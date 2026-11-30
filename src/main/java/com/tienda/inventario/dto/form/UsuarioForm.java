package com.tienda.inventario.dto.form;

import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UsuarioForm {

	@NotBlank(message = "El nombre es obligatorio.")
	@Size(max = 120, message = "Máximo 120 caracteres.")
	private String nombreCompleto;

	@NotBlank(message = "El usuario es obligatorio.")
	@Pattern(regexp = "^\\S*$", message = "El usuario no puede tener espacios.")
	@Size(max = 40, message = "Máximo 40 caracteres.")
	private String username;

	@NotNull(message = "Elija un perfil.")
	private Rol rol = Rol.OPERADOR;

	/** Solo al crear: contraseña temporal que el usuario cambiará en su primer ingreso. */
	private String claveTemporal;

	public static UsuarioForm desde(Usuario usuario) {
		UsuarioForm form = new UsuarioForm();
		form.setNombreCompleto(usuario.getNombreCompleto());
		form.setUsername(usuario.getUsername());
		form.setRol(usuario.getRol());
		return form;
	}

}
