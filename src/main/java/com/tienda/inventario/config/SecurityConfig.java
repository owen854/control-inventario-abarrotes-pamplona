package com.tienda.inventario.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Seguridad web: formulario de inicio de sesión, rutas públicas y cierre de sesión.
 * CSRF queda activo (Thymeleaf incluye el token en cada {@code th:action}).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

	private static final String[] RUTAS_PUBLICAS = {
			"/login", "/privacidad", "/error", "/css/**", "/js/**", "/img/**", "/vendor/**"
	};

	@Bean
	public SecurityFilterChain filtroDeSeguridad(HttpSecurity http) throws Exception {
		http
				.authorizeHttpRequests(rutas -> rutas
						.requestMatchers(RUTAS_PUBLICAS).permitAll()
						.anyRequest().authenticated())
				.formLogin(formulario -> formulario
						.loginPage("/login")
						.defaultSuccessUrl("/", true)
						.permitAll())
				.logout(salida -> salida
						.logoutSuccessUrl("/login?salir")
						.permitAll());
		return http.build();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	/**
	 * Usuario provisional del Sprint 0: un administrador en memoria cuyas credenciales salen
	 * de las variables de entorno ADMIN_USER_INICIAL y ADMIN_PASSWORD_INICIAL (o del archivo
	 * .env en desarrollo). Se reemplaza por UsuarioDetailsService con usuarios en base de
	 * datos en el Sprint 1 (RF-01, RF-03).
	 */
	@Bean
	public UserDetailsService usuariosProvisionales(
			@Value("${ADMIN_USER_INICIAL:}") String usuario,
			@Value("${ADMIN_PASSWORD_INICIAL:}") String contrasena,
			PasswordEncoder passwordEncoder) {
		if (usuario.isBlank() || contrasena.isBlank()) {
			throw new IllegalStateException("Faltan ADMIN_USER_INICIAL y ADMIN_PASSWORD_INICIAL: "
					+ "copie .env.example como .env y asígneles un valor.");
		}
		UserDetails administrador = User.withUsername(usuario)
				.password(passwordEncoder.encode(contrasena))
				.roles("ADMIN")
				.build();
		return new InMemoryUserDetailsManager(administrador);
	}

}
