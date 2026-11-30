package com.tienda.inventario.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tienda.inventario.dto.form.ProveedorForm;
import com.tienda.inventario.service.ProveedorService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Gestión de proveedores (RF-07). Solo administrador. */
@Controller
@RequestMapping("/proveedores")
@RequiredArgsConstructor
public class ProveedorController {

	private final ProveedorService proveedorService;

	@GetMapping
	public String listar(Model model) {
		model.addAttribute("proveedores", proveedorService.listar());
		return "proveedores/lista";
	}

	@GetMapping("/nuevo")
	public String nuevo(Model model) {
		model.addAttribute("form", new ProveedorForm());
		return "proveedores/formulario";
	}

	@PostMapping
	public String crear(@Valid @ModelAttribute("form") ProveedorForm form, BindingResult resultado,
			RedirectAttributes redireccion) {
		if (resultado.hasErrors()) {
			return "proveedores/formulario";
		}
		proveedorService.crear(form);
		redireccion.addFlashAttribute("mensajeExito", "Proveedor guardado");
		return "redirect:/proveedores";
	}

	@GetMapping("/{id}/editar")
	public String editar(@PathVariable Long id, Model model) {
		model.addAttribute("form", ProveedorForm.desde(proveedorService.obtener(id)));
		model.addAttribute("proveedorId", id);
		return "proveedores/formulario";
	}

	@PostMapping("/{id}")
	public String actualizar(@PathVariable Long id, @Valid @ModelAttribute("form") ProveedorForm form,
			BindingResult resultado, Model model, RedirectAttributes redireccion) {
		if (resultado.hasErrors()) {
			model.addAttribute("proveedorId", id);
			return "proveedores/formulario";
		}
		proveedorService.actualizar(id, form);
		redireccion.addFlashAttribute("mensajeExito", "Proveedor guardado");
		return "redirect:/proveedores";
	}

	@PostMapping("/{id}/activar")
	public String activar(@PathVariable Long id, RedirectAttributes redireccion) {
		proveedorService.cambiarEstado(id, true);
		redireccion.addFlashAttribute("mensajeExito", "Proveedor activado");
		return "redirect:/proveedores";
	}

	@PostMapping("/{id}/desactivar")
	public String desactivar(@PathVariable Long id, RedirectAttributes redireccion) {
		proveedorService.cambiarEstado(id, false);
		redireccion.addFlashAttribute("mensajeExito", "Proveedor desactivado");
		return "redirect:/proveedores";
	}

}
