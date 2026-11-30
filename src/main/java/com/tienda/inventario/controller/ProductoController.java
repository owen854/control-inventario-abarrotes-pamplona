package com.tienda.inventario.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tienda.inventario.dto.form.ProductoForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.model.Producto;
import com.tienda.inventario.service.ProductoService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Productos (RF-08, RF-09) y su detalle con lotes en orden FEFO (RF-11). Crear y editar es del ADMIN. */
@Controller
@RequestMapping("/productos")
@RequiredArgsConstructor
public class ProductoController {

	private final ProductoService productoService;

	@GetMapping
	public String listar(@RequestParam(defaultValue = "") String q,
			@RequestParam(name = "categoria", required = false) Long categoriaId,
			@RequestParam(defaultValue = "0") int pagina, Authentication autenticacion, Model model) {
		model.addAttribute("productos", productoService.listar(q, categoriaId, esAdministrador(autenticacion), pagina));
		model.addAttribute("categorias", productoService.categorias());
		model.addAttribute("q", q);
		model.addAttribute("categoriaId", categoriaId);
		return "productos/lista";
	}

	@GetMapping("/{id}")
	public String detalle(@PathVariable Long id, Model model) {
		model.addAttribute("producto", productoService.detalle(id));
		return "productos/detalle";
	}

	@GetMapping("/nuevo")
	@PreAuthorize("hasRole('ADMIN')")
	public String nuevo(Model model) {
		model.addAttribute("form", new ProductoForm());
		agregarOpciones(model, null, null);
		return "productos/formulario";
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	public String crear(@Valid @ModelAttribute("form") ProductoForm form, BindingResult resultado, Model model,
			RedirectAttributes redireccion) {
		if (!resultado.hasErrors()) {
			try {
				Producto creado = productoService.crear(form);
				redireccion.addFlashAttribute("mensajeExito", "Producto creado: " + creado.getNombre());
				return "redirect:/productos";
			} catch (CampoInvalidoException error) {
				resultado.rejectValue(error.getCampo(), "invalido", error.getMessage());
			}
		}
		agregarOpciones(model, null, null);
		return "productos/formulario";
	}

	@GetMapping("/{id}/editar")
	@PreAuthorize("hasRole('ADMIN')")
	public String editar(@PathVariable Long id, Model model) {
		ProductoForm form = productoService.formulario(id);
		model.addAttribute("form", form);
		model.addAttribute("productoId", id);
		agregarOpciones(model, form.getCategoriaId(), form.getProveedorId());
		return "productos/formulario";
	}

	@PostMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public String actualizar(@PathVariable Long id, @Valid @ModelAttribute("form") ProductoForm form,
			BindingResult resultado, Model model, RedirectAttributes redireccion) {
		if (!resultado.hasErrors()) {
			try {
				productoService.actualizar(id, form);
				redireccion.addFlashAttribute("mensajeExito", "Producto actualizado");
				return "redirect:/productos";
			} catch (CampoInvalidoException error) {
				resultado.rejectValue(error.getCampo(), "invalido", error.getMessage());
			}
		}
		model.addAttribute("productoId", id);
		agregarOpciones(model, form.getCategoriaId(), form.getProveedorId());
		return "productos/formulario";
	}

	@PostMapping("/{id}/activar")
	@PreAuthorize("hasRole('ADMIN')")
	public String activar(@PathVariable Long id, RedirectAttributes redireccion) {
		productoService.cambiarEstado(id, true);
		redireccion.addFlashAttribute("mensajeExito", "Producto activado");
		return "redirect:/productos";
	}

	@PostMapping("/{id}/desactivar")
	@PreAuthorize("hasRole('ADMIN')")
	public String desactivar(@PathVariable Long id, RedirectAttributes redireccion) {
		productoService.cambiarEstado(id, false);
		redireccion.addFlashAttribute("mensajeExito", "Producto desactivado");
		return "redirect:/productos";
	}

	private void agregarOpciones(Model model, Long categoriaActualId, Long proveedorActualId) {
		model.addAttribute("categorias", productoService.categoriasParaFormulario(categoriaActualId));
		model.addAttribute("proveedores", productoService.proveedoresParaFormulario(proveedorActualId));
	}

	private static boolean esAdministrador(Authentication autenticacion) {
		return autenticacion != null && autenticacion.getAuthorities().stream()
				.anyMatch(permiso -> "ROLE_ADMIN".equals(permiso.getAuthority()));
	}

}
