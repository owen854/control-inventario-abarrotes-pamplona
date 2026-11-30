package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.tienda.inventario.dto.form.CambioClaveForm;
import com.tienda.inventario.dto.form.UsuarioForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

	@Mock
	private UsuarioRepository usuarioRepository;

	private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

	private UsuarioService servicio;

	@BeforeEach
	void crearServicio() {
		servicio = new UsuarioService(usuarioRepository, passwordEncoder);
	}

	@Test
	void crear_guardaElUsuarioEnMinusculasConClaveCifradaYTemporal() {
		when(usuarioRepository.existsByUsernameIgnoreCase("agomez")).thenReturn(false);
		when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

		Usuario creado = servicio.crear(form(" Ana Gómez ", " AGomez ", Rol.OPERADOR, "temporal-123"));

		assertThat(creado.getUsername()).isEqualTo("agomez");
		assertThat(creado.getNombreCompleto()).isEqualTo("Ana Gómez");
		assertThat(creado.isDebeCambiarClave()).isTrue();
		assertThat(passwordEncoder.matches("temporal-123", creado.getPasswordHash())).isTrue();
	}

	@Test
	void crear_conUsuarioRepetido_reportaElCampo() {
		when(usuarioRepository.existsByUsernameIgnoreCase("agomez")).thenReturn(true);

		assertThatThrownBy(() -> servicio.crear(form("Ana Gómez", "agomez", Rol.OPERADOR, "temporal-123")))
				.isInstanceOf(CampoInvalidoException.class)
				.hasMessage("Ese usuario ya existe.")
				.extracting("campo").isEqualTo("username");
		verify(usuarioRepository, never()).save(any());
	}

	@Test
	void crear_conClaveTemporalCorta_esRechazado() {
		assertThatThrownBy(() -> servicio.crear(form("Ana Gómez", "agomez", Rol.OPERADOR, "1234")))
				.isInstanceOf(CampoInvalidoException.class)
				.hasMessage("Mínimo 8 caracteres.")
				.extracting("campo").isEqualTo("claveTemporal");
	}

	@Test
	void cambiarEstado_noPermiteDesactivarseASiMismo() {
		Usuario admin = usuario(1L, Rol.ADMIN, true);
		when(usuarioRepository.findById(1L)).thenReturn(Optional.of(admin));

		assertThatThrownBy(() -> servicio.cambiarEstado(1L, false, 1L))
				.isInstanceOf(NegocioException.class)
				.hasMessage("No puede desactivar su propio usuario.");
		assertThat(admin.isActivo()).isTrue();
	}

	@Test
	void cambiarEstado_noPermiteDesactivarAlUltimoAdministrador() {
		when(usuarioRepository.findById(2L)).thenReturn(Optional.of(usuario(2L, Rol.ADMIN, true)));
		when(usuarioRepository.countByRolAndActivoTrue(Rol.ADMIN)).thenReturn(1L);

		assertThatThrownBy(() -> servicio.cambiarEstado(2L, false, 1L))
				.hasMessage("Debe quedar al menos un administrador activo.");
	}

	@Test
	void cambiarEstado_desactivaAUnOperador() {
		Usuario operador = usuario(3L, Rol.OPERADOR, true);
		when(usuarioRepository.findById(3L)).thenReturn(Optional.of(operador));

		servicio.cambiarEstado(3L, false, 1L);

		assertThat(operador.isActivo()).isFalse();
	}

	@Test
	void actualizar_noPermiteQuitarleElPerfilAlUltimoAdministrador() {
		when(usuarioRepository.findById(1L)).thenReturn(Optional.of(usuario(1L, Rol.ADMIN, true)));
		when(usuarioRepository.existsByUsernameIgnoreCaseAndIdNot("lperez", 1L)).thenReturn(false);
		when(usuarioRepository.countByRolAndActivoTrue(Rol.ADMIN)).thenReturn(1L);

		assertThatThrownBy(() -> servicio.actualizar(1L, form("Luis Pérez", "lperez", Rol.OPERADOR, null)))
				.isInstanceOf(CampoInvalidoException.class)
				.extracting("campo").isEqualTo("rol");
	}

	@Test
	void restablecerClave_generaUnaTemporalQueDebeCambiarse() {
		Usuario operador = usuario(3L, Rol.OPERADOR, true);
		operador.setDebeCambiarClave(false);
		when(usuarioRepository.findById(3L)).thenReturn(Optional.of(operador));

		String temporal = servicio.restablecerClave(3L);

		assertThat(temporal).startsWith("Tmp-").hasSize(10);
		assertThat(passwordEncoder.matches(temporal, operador.getPasswordHash())).isTrue();
		assertThat(operador.isDebeCambiarClave()).isTrue();
	}

	@Test
	void cambiarClave_conLaActualIncorrecta_esRechazado() {
		when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioConClave(3L, "clave-actual")));

		assertThatThrownBy(() -> servicio.cambiarClave(3L, clave("otra-clave", "nueva-clave-1", "nueva-clave-1")))
				.hasMessage("La contraseña actual no es correcta.")
				.extracting("campo").isEqualTo("actual");
	}

	@Test
	void cambiarClave_conConfirmacionDistinta_esRechazado() {
		when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioConClave(3L, "clave-actual")));

		assertThatThrownBy(() -> servicio.cambiarClave(3L, clave("clave-actual", "nueva-clave-1", "nueva-clave-2")))
				.hasMessage("Las contraseñas no coinciden.")
				.extracting("campo").isEqualTo("confirmacion");
	}

	@Test
	void cambiarClave_valida_actualizaLaClaveYQuitaLaMarcaDeTemporal() {
		Usuario usuario = usuarioConClave(3L, "clave-actual");
		when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario));

		servicio.cambiarClave(3L, clave("clave-actual", "nueva-clave-1", "nueva-clave-1"));

		assertThat(passwordEncoder.matches("nueva-clave-1", usuario.getPasswordHash())).isTrue();
		assertThat(usuario.isDebeCambiarClave()).isFalse();
	}

	@Test
	void crearAdministradorInicial_soloSiNoHayNinguno() {
		when(usuarioRepository.existsByRol(Rol.ADMIN)).thenReturn(true);

		assertThat(servicio.crearAdministradorInicialSiNoHay("admin", "clave-inicial")).isFalse();
		verify(usuarioRepository, never()).save(any());
	}

	@Test
	void crearAdministradorInicial_sinVariables_explicaQueFalta() {
		when(usuarioRepository.existsByRol(Rol.ADMIN)).thenReturn(false);

		assertThatThrownBy(() -> servicio.crearAdministradorInicialSiNoHay("", ""))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("ADMIN_USER_INICIAL");
	}

	private static UsuarioForm form(String nombre, String username, Rol rol, String clave) {
		UsuarioForm form = new UsuarioForm();
		form.setNombreCompleto(nombre);
		form.setUsername(username);
		form.setRol(rol);
		form.setClaveTemporal(clave);
		return form;
	}

	private static CambioClaveForm clave(String actual, String nueva, String confirmacion) {
		CambioClaveForm form = new CambioClaveForm();
		form.setActual(actual);
		form.setNueva(nueva);
		form.setConfirmacion(confirmacion);
		return form;
	}

	private static Usuario usuario(Long id, Rol rol, boolean activo) {
		Usuario usuario = new Usuario();
		usuario.setId(id);
		usuario.setNombreCompleto("Usuario " + id);
		usuario.setUsername("usuario" + id);
		usuario.setRol(rol);
		usuario.setActivo(activo);
		return usuario;
	}

	private Usuario usuarioConClave(Long id, String clave) {
		Usuario usuario = usuario(id, Rol.OPERADOR, true);
		usuario.setPasswordHash(passwordEncoder.encode(clave));
		return usuario;
	}

}
