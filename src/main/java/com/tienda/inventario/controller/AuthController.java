package com.tienda.inventario.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tienda.inventario.dto.form.CambioClaveForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.security.UsuarioAutenticado;
import com.tienda.inventario.service.UsuarioService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Inicio de sesión (RF-01), cambio de contraseña (RF-04) y aviso de privacidad (RF-05). */
@Controller
@RequiredArgsConstructor
public class AuthController {

	private final UsuarioService usuarioService;

	@GetMapping("/login")
	public String login() {
		return "auth/login";
	}

	@GetMapping("/privacidad")
	public String privacidad() {
		return "privacidad";
	}

	@GetMapping("/cuenta/clave")
	public String cambiarClave(@AuthenticationPrincipal UsuarioAutenticado usuario, Model model) {
		model.addAttribute("form", new CambioClaveForm());
		model.addAttribute("obligatorio", usuario != null && usuario.isDebeCambiarClave());
		return "auth/cambiar-clave";
	}

	@PostMapping("/cuenta/clave")
	public String guardarClave(@AuthenticationPrincipal UsuarioAutenticado usuario,
			@Valid @ModelAttribute("form") CambioClaveForm form, BindingResult resultado,
			Model model, RedirectAttributes redireccion) {
		if (!resultado.hasErrors()) {
			try {
				usuarioService.cambiarClave(usuario.getId(), form);
			} catch (CampoInvalidoException error) {
				resultado.rejectValue(error.getCampo(), "invalido", error.getMessage());
			}
		}
		if (resultado.hasErrors()) {
			model.addAttribute("obligatorio", usuario.isDebeCambiarClave());
			return "auth/cambiar-clave";
		}
		usuario.marcarClaveCambiada();
		redireccion.addFlashAttribute("mensajeExito", "Contraseña actualizada");
		return "redirect:/";
	}

}
