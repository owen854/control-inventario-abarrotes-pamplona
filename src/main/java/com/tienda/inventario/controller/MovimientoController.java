package com.tienda.inventario.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tienda.inventario.config.FormatoVista;
import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.exception.ValidacionException;
import com.tienda.inventario.security.UsuarioAutenticado;
import com.tienda.inventario.service.MovimientoService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Registro de movimientos. Sprint 2: entradas de mercancía (RF-10, RF-12). */
@Controller
@RequestMapping("/movimientos")
@RequiredArgsConstructor
public class MovimientoController {

	private final MovimientoService movimientoService;
	private final FormatoVista formato;

	@GetMapping("/entrada")
	public String entrada(@RequestParam(name = "producto", required = false) Long productoId, Model model) {
		MovimientoService.OpcionesEntrada opciones = movimientoService.opcionesEntrada();
		EntradaForm form = new EntradaForm();
		opciones.productos().stream()
				.filter(producto -> producto.id().equals(productoId))
				.findFirst()
				.ifPresent(producto -> {
					form.setProductoId(producto.id());
					form.setProveedorId(producto.proveedorId());
				});
		model.addAttribute("form", form);
		model.addAttribute("opciones", opciones);
		return "movimientos/entrada";
	}

	@PostMapping("/entrada")
	public String registrarEntrada(@Valid @ModelAttribute("form") EntradaForm form, BindingResult resultado,
			@AuthenticationPrincipal UsuarioAutenticado usuario, Model model, RedirectAttributes redireccion) {
		movimientoService.validarEntrada(form).forEach((campo, mensaje) -> rechazar(resultado, campo, mensaje));
		if (!resultado.hasErrors()) {
			try {
				MovimientoService.EntradaRegistrada entrada = movimientoService.registrarEntrada(form, usuario.getId());
				String resumen = "Entrada registrada: se creó el lote "
						+ formato.codigoLote(entrada.codigoLote(), entrada.loteId()) + " con "
						+ formato.cantidad(entrada.cantidad(), entrada.unidad());
				redireccion.addFlashAttribute("mensajeExito", resumen);
				redireccion.addFlashAttribute("entradaRegistrada", resumen + " de " + entrada.producto() + ".");
				return "redirect:/movimientos/entrada";
			} catch (ValidacionException error) {
				error.getErrores().forEach((campo, mensaje) -> rechazar(resultado, campo, mensaje));
			}
		}
		model.addAttribute("opciones", movimientoService.opcionesEntrada());
		return "movimientos/entrada";
	}

	private static void rechazar(BindingResult resultado, String campo, String mensaje) {
		if (!resultado.hasFieldErrors(campo)) {
			resultado.rejectValue(campo, "invalido", mensaje);
		}
	}

}
