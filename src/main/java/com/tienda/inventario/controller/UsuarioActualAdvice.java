package com.tienda.inventario.controller;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.tienda.inventario.security.UsuarioAutenticado;
import com.tienda.inventario.service.AlertaService;

import lombok.RequiredArgsConstructor;

@ControllerAdvice
@RequiredArgsConstructor
public class UsuarioActualAdvice {

	private static final DateTimeFormatter FORMATO_HOY =
			DateTimeFormatter.ofPattern("EEEE dd/MM/yyyy", Locale.forLanguageTag("es-CO"));

	private final Clock clock;
	private final ObjectProvider<AlertaService> alertas;

	@ModelAttribute
	public void agregarUsuarioActual(Model model) {
		model.addAttribute("hoy", LocalDate.now(clock).format(FORMATO_HOY));
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion == null || !autenticacion.isAuthenticated()
				|| autenticacion instanceof AnonymousAuthenticationToken) {
			return;
		}
		boolean esAdmin = autenticacion.getAuthorities().stream()
				.anyMatch(permiso -> "ROLE_ADMIN".equals(permiso.getAuthority()));
		String nombre = autenticacion.getPrincipal() instanceof UsuarioAutenticado usuario
				? usuario.getNombreCompleto()
				: autenticacion.getName();
		model.addAttribute("usuarioActual", nombre);
		model.addAttribute("usuarioLogin", autenticacion.getName());
		model.addAttribute("iniciales", UsuarioAutenticado.iniciales(nombre));
		model.addAttribute("esAdmin", esAdmin);
		AlertaService alertaService = alertas.getIfAvailable();
		if (alertaService != null) {
			// Contador de alertas activas en el menú (RF-23).
			model.addAttribute("totalAlertas", alertaService.contarAlertas());
		}
	}

}
