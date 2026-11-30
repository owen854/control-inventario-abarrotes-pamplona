package com.tienda.inventario.security;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.SessionFlashMapManager;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Tras ingresar: si la contraseña es temporal va a cambiarla; si no, al inicio con un saludo. */
public class IngresoExitosoHandler implements AuthenticationSuccessHandler {

	private final SessionFlashMapManager flashMapManager = new SessionFlashMapManager();

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication autenticacion) throws IOException {
		String contexto = request.getContextPath();
		if (autenticacion.getPrincipal() instanceof UsuarioAutenticado usuario) {
			if (usuario.isDebeCambiarClave()) {
				response.sendRedirect(contexto + CambioClaveObligatorioInterceptor.RUTA_CAMBIO_CLAVE);
				return;
			}
			FlashMap saludo = new FlashMap();
			saludo.put("mensajeExito", "Bienvenido, " + usuario.getPrimerNombre());
			saludo.setTargetRequestPath(contexto + "/");
			flashMapManager.saveOutputFlashMap(saludo, request, response);
		}
		response.sendRedirect(contexto + "/");
	}

}
