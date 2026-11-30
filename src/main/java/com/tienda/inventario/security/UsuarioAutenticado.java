package com.tienda.inventario.security;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;

import lombok.Getter;

@Getter
public class UsuarioAutenticado implements UserDetails, CredentialsContainer {

	private final Long id;
	private final String username;
	private String password;
	private final String nombreCompleto;
	private final Rol rol;
	private final boolean activo;
	private volatile boolean debeCambiarClave;

	public UsuarioAutenticado(Usuario usuario) {
		this.id = usuario.getId();
		this.username = usuario.getUsername();
		this.password = usuario.getPasswordHash();
		this.nombreCompleto = usuario.getNombreCompleto();
		this.rol = usuario.getRol();
		this.activo = usuario.isActivo();
		this.debeCambiarClave = usuario.isDebeCambiarClave();
	}

	public void marcarClaveCambiada() {
		this.debeCambiarClave = false;
	}

	public boolean isAdministrador() {
		return rol == Rol.ADMIN;
	}

	public String getPrimerNombre() {
		return nombreCompleto.trim().split("\\s+")[0];
	}

	public static String iniciales(String nombre) {
		return Arrays.stream(nombre.trim().split("\\s+"))
				.filter(parte -> !parte.isEmpty())
				.limit(2)
				.map(parte -> parte.substring(0, 1).toUpperCase(Locale.ROOT))
				.collect(Collectors.joining());
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + rol.name()));
	}

	@Override
	public void eraseCredentials() {
		this.password = null;
	}

}
