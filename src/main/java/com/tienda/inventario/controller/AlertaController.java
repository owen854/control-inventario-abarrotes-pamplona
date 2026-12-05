package com.tienda.inventario.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.exception.RecursoNoEncontradoException;
import com.tienda.inventario.service.AgotamientoService;
import com.tienda.inventario.service.AlertaService;

import lombok.RequiredArgsConstructor;

/** Alertas de stock (RF-19) y de vencimiento (RF-20), y solicitudes no atendidas de los agotados (RF-32). */
@Controller
@RequiredArgsConstructor
public class AlertaController {

	private final AlertaService alertaService;
	private final AgotamientoService agotamientoService;

	@GetMapping("/alertas")
	public String alertas(@RequestParam(defaultValue = "stock") String tab, @RequestParam(defaultValue = "") String f,
			Model model) {
		model.addAttribute("alertas", alertaService.vistaAlertas(tab, f));
		model.addAttribute("solicitudes", agotamientoService.solicitudesPorProducto());
		return "alertas/lista";
	}

	/** Un cliente pidió un producto agotado y no se le pudo vender: suma una solicitud a su agotamiento abierto. */
	@PostMapping("/alertas/solicitudes")
	public String registrarSolicitud(@RequestParam Long productoId, @RequestParam(defaultValue = "") String f,
			RedirectAttributes redireccion) {
		try {
			AgotamientoService.SolicitudRegistrada solicitud = agotamientoService.registrarSolicitudNoAtendida(productoId);
			redireccion.addFlashAttribute("mensajeExito", "Solicitud no atendida registrada: " + solicitud.producto()
					+ " (" + solicitud.solicitudes() + (solicitud.solicitudes() == 1 ? " solicitud" : " solicitudes")
					+ " en este agotamiento).");
		} catch (NegocioException | RecursoNoEncontradoException error) {
			redireccion.addFlashAttribute("mensajeError", error.getMessage());
		}
		redireccion.addAttribute("tab", "stock");
		if (!f.isBlank()) {
			redireccion.addAttribute("f", f);
		}
		return "redirect:/alertas";
	}

}
