package com.tienda.inventario.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Mientras el usuario tenga una contraseña temporal, solo puede ir a la pantalla para cambiarla. */
public class CambioClaveObligatorioInterceptor implements HandlerInterceptor {

	public static final String RUTA_CAMBIO_CLAVE = "/cuenta/clave";

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof UsuarioAutenticado usuario
				&& usuario.isDebeCambiarClave()) {
			response.sendRedirect(request.getContextPath() + RUTA_CAMBIO_CLAVE);
			return false;
		}
		return true;
	}

}
