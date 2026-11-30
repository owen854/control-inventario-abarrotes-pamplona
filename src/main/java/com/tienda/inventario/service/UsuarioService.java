package com.tienda.inventario.service;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tienda.inventario.dto.form.CambioClaveForm;
import com.tienda.inventario.dto.form.UsuarioForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.UsuarioRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class UsuarioService {

	static final int LONGITUD_MINIMA_CLAVE = 8;
	static final int LONGITUD_MAXIMA_CLAVE = 72;
	private static final String ALFABETO_CLAVE_TEMPORAL = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
	private static final SecureRandom ALEATORIO = new SecureRandom();

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;

	@Transactional(readOnly = true)
	public List<Usuario> listar() {
		return usuarioRepository.findAllByOrderByNombreCompletoAsc();
	}

	@Transactional(readOnly = true)
	public Usuario obtener(Long id) {
		return usuarioRepository.findById(id)
				.orElseThrow(() -> new RecursoNoEncontradoException("El usuario no existe."));
	}

	public Usuario crear(UsuarioForm form) {
		String username = normalizar(form.getUsername());
		validarLongitudClave("claveTemporal", form.getClaveTemporal());
		if (usuarioRepository.existsByUsernameIgnoreCase(username)) {
			throw new CampoInvalidoException("username", "Ese usuario ya existe.");
		}
		Usuario usuario = new Usuario();
		usuario.setNombreCompleto(form.getNombreCompleto().trim());
		usuario.setUsername(username);
		usuario.setRol(form.getRol());
		usuario.setPasswordHash(passwordEncoder.encode(form.getClaveTemporal()));
		usuario.setDebeCambiarClave(true);
		return usuarioRepository.save(usuario);
	}

	public Usuario actualizar(Long id, UsuarioForm form) {
		Usuario usuario = obtener(id);
		String username = normalizar(form.getUsername());
		if (usuarioRepository.existsByUsernameIgnoreCaseAndIdNot(username, id)) {
			throw new CampoInvalidoException("username", "Ese usuario ya existe.");
		}
		if (esAdministradorActivo(usuario) && form.getRol() != Rol.ADMIN && esElUnicoAdministradorActivo()) {
			throw new CampoInvalidoException("rol", "Debe quedar al menos un administrador activo.");
		}
		usuario.setNombreCompleto(form.getNombreCompleto().trim());
		usuario.setUsername(username);
		usuario.setRol(form.getRol());
		return usuario;
	}

	public Usuario cambiarEstado(Long id, boolean activo, Long idUsuarioActual) {
		Usuario usuario = obtener(id);
		if (!activo) {
			if (usuario.getId().equals(idUsuarioActual)) {
				throw new NegocioException("No puede desactivar su propio usuario.");
			}
			if (esAdministradorActivo(usuario) && esElUnicoAdministradorActivo()) {
				throw new NegocioException("Debe quedar al menos un administrador activo.");
			}
		}
		usuario.setActivo(activo);
		return usuario;
	}

	/** Genera una contraseña temporal, la asigna y la devuelve para entregársela al usuario. */
	public String restablecerClave(Long id) {
		Usuario usuario = obtener(id);
		String temporal = generarClaveTemporal();
		usuario.setPasswordHash(passwordEncoder.encode(temporal));
		usuario.setDebeCambiarClave(true);
		return temporal;
	}

	public void cambiarClave(Long idUsuario, CambioClaveForm form) {
		Usuario usuario = obtener(idUsuario);
		if (!passwordEncoder.matches(form.getActual(), usuario.getPasswordHash())) {
			throw new CampoInvalidoException("actual", "La contraseña actual no es correcta.");
		}
		validarLongitudClave("nueva", form.getNueva());
		if (!form.getNueva().equals(form.getConfirmacion())) {
			throw new CampoInvalidoException("confirmacion", "Las contraseñas no coinciden.");
		}
		if (form.getNueva().equals(form.getActual())) {
			throw new CampoInvalidoException("nueva", "La nueva contraseña debe ser distinta de la actual.");
		}
		usuario.setPasswordHash(passwordEncoder.encode(form.getNueva()));
		usuario.setDebeCambiarClave(false);
	}

	/**
	 * Crea el primer administrador si aún no hay ninguno (ARQUITECTURA.md §7).
	 * Devuelve true si lo creó.
	 */
	public boolean crearAdministradorInicialSiNoHay(String username, String clave) {
		if (usuarioRepository.existsByRol(Rol.ADMIN)) {
			return false;
		}
		if (username == null || username.isBlank() || clave == null || clave.isBlank()) {
			throw new IllegalStateException("No hay ningún administrador: defina ADMIN_USER_INICIAL y "
					+ "ADMIN_PASSWORD_INICIAL (archivo .env) para crear el primero.");
		}
		Usuario administrador = new Usuario();
		administrador.setNombreCompleto("Administrador");
		administrador.setUsername(normalizar(username));
		administrador.setRol(Rol.ADMIN);
		administrador.setPasswordHash(passwordEncoder.encode(clave));
		administrador.setDebeCambiarClave(true);
		usuarioRepository.save(administrador);
		return true;
	}

	private boolean esAdministradorActivo(Usuario usuario) {
		return usuario.getRol() == Rol.ADMIN && usuario.isActivo();
	}

	private boolean esElUnicoAdministradorActivo() {
		return usuarioRepository.countByRolAndActivoTrue(Rol.ADMIN) <= 1;
	}

	private static void validarLongitudClave(String campo, String clave) {
		if (clave == null || clave.length() < LONGITUD_MINIMA_CLAVE) {
			throw new CampoInvalidoException(campo, "Mínimo 8 caracteres.");
		}
		if (clave.length() > LONGITUD_MAXIMA_CLAVE) {
			throw new CampoInvalidoException(campo, "Máximo 72 caracteres.");
		}
	}

	private static String normalizar(String username) {
		return username.trim().toLowerCase(Locale.ROOT);
	}

	private static String generarClaveTemporal() {
		StringBuilder clave = new StringBuilder("Tmp-");
		for (int i = 0; i < 6; i++) {
			clave.append(ALFABETO_CLAVE_TEMPORAL.charAt(ALEATORIO.nextInt(ALFABETO_CLAVE_TEMPORAL.length())));
		}
		return clave.toString();
	}

}
