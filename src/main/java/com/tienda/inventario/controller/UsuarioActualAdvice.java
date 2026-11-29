package com.tienda.inventario.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;


@ControllerAdvice
public class UsuarioActualAdvice {

	@ModelAttribute
	public void agregarUsuarioActual(Model model) {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion == null || !autenticacion.isAuthenticated()
				|| autenticacion instanceof AnonymousAuthenticationToken) {
			return;
		}
		boolean esAdmin = autenticacion.getAuthorities().stream()
				.anyMatch(permiso -> "ROLE_ADMIN".equals(permiso.getAuthority()));
		model.addAttribute("usuarioActual", autenticacion.getName());
		model.addAttribute("esAdmin", esAdmin);
	}

}
