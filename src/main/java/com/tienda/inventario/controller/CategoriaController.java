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

import com.tienda.inventario.dto.form.CategoriaForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.service.CategoriaService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Gestión de categorías (RF-06). Solo administrador. */
@Controller
@RequestMapping("/categorias")
@RequiredArgsConstructor
public class CategoriaController {

	private final CategoriaService categoriaService;

	@GetMapping
	public String listar(Model model) {
		model.addAttribute("categorias", categoriaService.listar());
		return "categorias/lista";
	}

	@GetMapping("/nueva")
	public String nueva(Model model) {
		model.addAttribute("form", new CategoriaForm());
		return "categorias/formulario";
	}

	@PostMapping
	public String crear(@Valid @ModelAttribute("form") CategoriaForm form, BindingResult resultado,
			RedirectAttributes redireccion) {
		if (!resultado.hasErrors()) {
			try {
				categoriaService.crear(form);
				redireccion.addFlashAttribute("mensajeExito", "Categoría guardada");
				return "redirect:/categorias";
			} catch (CampoInvalidoException error) {
				resultado.rejectValue(error.getCampo(), "invalido", error.getMessage());
			}
		}
		return "categorias/formulario";
	}

	@GetMapping("/{id}/editar")
	public String editar(@PathVariable Long id, Model model) {
		model.addAttribute("form", CategoriaForm.desde(categoriaService.obtener(id)));
		model.addAttribute("categoriaId", id);
		return "categorias/formulario";
	}

	@PostMapping("/{id}")
	public String actualizar(@PathVariable Long id, @Valid @ModelAttribute("form") CategoriaForm form,
			BindingResult resultado, Model model, RedirectAttributes redireccion) {
		if (!resultado.hasErrors()) {
			try {
				categoriaService.actualizar(id, form);
				redireccion.addFlashAttribute("mensajeExito", "Categoría guardada");
				return "redirect:/categorias";
			} catch (CampoInvalidoException error) {
				resultado.rejectValue(error.getCampo(), "invalido", error.getMessage());
			}
		}
		model.addAttribute("categoriaId", id);
		return "categorias/formulario";
	}

	@PostMapping("/{id}/activar")
	public String activar(@PathVariable Long id, RedirectAttributes redireccion) {
		categoriaService.cambiarEstado(id, true);
		redireccion.addFlashAttribute("mensajeExito", "Categoría activada");
		return "redirect:/categorias";
	}

	@PostMapping("/{id}/desactivar")
	public String desactivar(@PathVariable Long id, RedirectAttributes redireccion) {
		categoriaService.cambiarEstado(id, false);
		redireccion.addFlashAttribute("mensajeExito", "Categoría desactivada");
		return "redirect:/categorias";
	}

}
