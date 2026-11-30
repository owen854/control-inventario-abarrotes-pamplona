package com.tienda.inventario.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.tienda.inventario.service.UsuarioService;

/** Al arrancar, crea el primer administrador con ADMIN_USER_INICIAL y ADMIN_PASSWORD_INICIAL si no hay ninguno. */
@Component
public class AdministradorInicial implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);

	private final UsuarioService usuarioService;
	private final String usuario;
	private final String clave;

	public AdministradorInicial(UsuarioService usuarioService,
			@Value("${ADMIN_USER_INICIAL:}") String usuario,
			@Value("${ADMIN_PASSWORD_INICIAL:}") String clave) {
		this.usuarioService = usuarioService;
		this.usuario = usuario;
		this.clave = clave;
	}

	@Override
	public void run(ApplicationArguments argumentos) {
		if (usuarioService.crearAdministradorInicialSiNoHay(usuario, clave)) {
			log.info("Se creó el administrador inicial '{}'; deberá cambiar la contraseña en su primer ingreso.", usuario);
		}
	}

}
