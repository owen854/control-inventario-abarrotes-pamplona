package com.tienda.inventario.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import com.tienda.inventario.security.IngresoExitosoHandler;
import com.tienda.inventario.security.UsuarioAutenticado;

/**
 * Seguridad web: formulario de inicio de sesión, rutas públicas, rutas del administrador y cierre de sesión.
 * CSRF queda activo (Thymeleaf incluye el token en cada {@code th:action}).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

	private static final String[] RUTAS_PUBLICAS = {
			"/login", "/privacidad", "/error", "/css/**", "/js/**", "/img/**", "/vendor/**"
	};

	private static final String[] RUTAS_ADMINISTRADOR = {
			"/usuarios/**", "/categorias/**", "/proveedores/**", "/configuracion/**", "/carga-inicial/**",
			"/movimientos/ajustes/**", "/reportes/bajas/**", "/reportes/indicadores/**"
	};

	@Bean
	public SecurityFilterChain filtroDeSeguridad(HttpSecurity http) throws Exception {
		http
				.authorizeHttpRequests(rutas -> rutas
						.requestMatchers(RUTAS_PUBLICAS).permitAll()
						.requestMatchers(RUTAS_ADMINISTRADOR).hasRole("ADMIN")
						.anyRequest().authenticated())
				.formLogin(formulario -> formulario
						.loginPage("/login")
						.successHandler(new IngresoExitosoHandler())
						.failureHandler((request, response, error) -> response.sendRedirect(request.getContextPath()
								+ (error instanceof DisabledException ? "/login?desactivado" : "/login?error")))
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
	 * Revisa que el usuario esté activo después de comprobar la contraseña, para no revelar
	 * a quien no la conoce que ese usuario existe.
	 */
	@Bean
	public DaoAuthenticationProvider proveedorDeAutenticacion(UserDetailsService usuarios, PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarios);
		proveedor.setPasswordEncoder(passwordEncoder);
		proveedor.setPostAuthenticationChecks(usuario -> {
			if (usuario instanceof UsuarioAutenticado autenticado && !autenticado.isActivo()) {
				throw new DisabledException("Usuario desactivado");
			}
		});
		return proveedor;
	}

}
