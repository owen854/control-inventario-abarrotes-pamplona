package com.tienda.inventario.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tienda.inventario.dto.form.UsuarioForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.security.UsuarioAutenticado;
import com.tienda.inventario.service.UsuarioService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Gestión de usuarios (RF-03). Solo administrador. */
@Controller
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

	private final UsuarioService usuarioService;

	@GetMapping
	public String listar(@AuthenticationPrincipal UsuarioAutenticado actual, Model model) {
		model.addAttribute("usuarios", usuarioService.listar());
		model.addAttribute("idActual", actual != null ? actual.getId() : null);
		return "usuarios/lista";
	}

	@GetMapping("/nuevo")
	public String nuevo(Model model) {
		model.addAttribute("form", new UsuarioForm());
		return "usuarios/formulario";
	}

	@PostMapping
	public String crear(@Valid @ModelAttribute("form") UsuarioForm form, BindingResult resultado,
			RedirectAttributes redireccion) {
		String claveTemporal = form.getClaveTemporal();
		if (claveTemporal == null || claveTemporal.length() < 8) {
			resultado.rejectValue("claveTemporal", "invalido", "Mínimo 8 caracteres.");
		}
		if (!resultado.hasErrors()) {
			try {
				Usuario creado = usuarioService.crear(form);
				redireccion.addFlashAttribute("mensajeExito", "Usuario creado: " + creado.getUsername());
				return "redirect:/usuarios";
			} catch (CampoInvalidoException error) {
				resultado.rejectValue(error.getCampo(), "invalido", error.getMessage());
			}
		}
		return "usuarios/formulario";
	}

	@GetMapping("/{id}/editar")
	public String editar(@PathVariable Long id, Model model) {
		model.addAttribute("form", UsuarioForm.desde(usuarioService.obtener(id)));
		model.addAttribute("usuarioId", id);
		return "usuarios/formulario";
	}

	@PostMapping("/{id}")
	public String actualizar(@PathVariable Long id, @Valid @ModelAttribute("form") UsuarioForm form,
			BindingResult resultado, Model model, RedirectAttributes redireccion) {
		if (!resultado.hasErrors()) {
			try {
				usuarioService.actualizar(id, form);
				redireccion.addFlashAttribute("mensajeExito", "Usuario actualizado");
				return "redirect:/usuarios";
			} catch (CampoInvalidoException error) {
				resultado.rejectValue(error.getCampo(), "invalido", error.getMessage());
			}
		}
		model.addAttribute("usuarioId", id);
		return "usuarios/formulario";
	}

	@PostMapping("/{id}/activar")
	public String activar(@PathVariable Long id, RedirectAttributes redireccion) {
		usuarioService.cambiarEstado(id, true, null);
		redireccion.addFlashAttribute("mensajeExito", "Usuario activado");
		return "redirect:/usuarios";
	}

	@PostMapping("/{id}/desactivar")
	public String desactivar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado actual,
			RedirectAttributes redireccion) {
		try {
			usuarioService.cambiarEstado(id, false, actual != null ? actual.getId() : null);
			redireccion.addFlashAttribute("mensajeExito", "Usuario desactivado");
		} catch (NegocioException error) {
			redireccion.addFlashAttribute("mensajeError", error.getMessage());
		}
		return "redirect:/usuarios";
	}

	@PostMapping("/{id}/restablecer-clave")
	public String restablecerClave(@PathVariable Long id, RedirectAttributes redireccion) {
		String usuario = usuarioService.obtener(id).getUsername();
		String temporal = usuarioService.restablecerClave(id);
		redireccion.addFlashAttribute("claveTemporalUsuario", usuario);
		redireccion.addFlashAttribute("claveTemporal", temporal);
		return "redirect:/usuarios";
	}

}
