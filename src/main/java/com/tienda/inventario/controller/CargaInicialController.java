package com.tienda.inventario.controller;

import java.io.IOException;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.exception.ValidacionException;
import com.tienda.inventario.security.UsuarioAutenticado;
import com.tienda.inventario.service.CargaInicialService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * Carga inicial del inventario (RF-31), solo para el administrador. La vista previa queda en la sesión hasta que se
 * confirma o se descarta.
 */
@Controller
@RequestMapping("/carga-inicial")
@RequiredArgsConstructor
public class CargaInicialController {

	static final String VISTA_PREVIA = "cargaInicialVistaPrevia";

	private final CargaInicialService cargaInicialService;

	@GetMapping
	public String inicio(HttpSession sesion, Model model) {
		model.addAttribute("vistaPrevia", sesion.getAttribute(VISTA_PREVIA));
		model.addAttribute("hayMovimientos", cargaInicialService.hayMovimientos());
		model.addAttribute("columnas", CargaInicialService.COLUMNAS);
		return "carga/index";
	}

	@GetMapping("/plantilla")
	public ResponseEntity<byte[]> plantilla() {
		return ReporteController.descargar(cargaInicialService.plantilla());
	}

	@PostMapping
	public String subir(@RequestParam(name = "archivo", required = false) MultipartFile archivo, HttpSession sesion,
			RedirectAttributes redireccion) {
		sesion.removeAttribute(VISTA_PREVIA);
		if (archivo == null || archivo.isEmpty()) {
			redireccion.addFlashAttribute("mensajeError", "Elige un archivo CSV.");
			return "redirect:/carga-inicial";
		}
		try {
			sesion.setAttribute(VISTA_PREVIA, cargaInicialService.leer(archivo.getOriginalFilename(), archivo.getBytes()));
		} catch (NegocioException error) {
			redireccion.addFlashAttribute("mensajeError", error.getMessage());
		} catch (IOException error) {
			redireccion.addFlashAttribute("mensajeError", "No se pudo leer el archivo. Intenta de nuevo.");
		}
		return "redirect:/carga-inicial";
	}

	@PostMapping("/confirmar")
	public String confirmar(HttpSession sesion, @AuthenticationPrincipal UsuarioAutenticado usuario,
			RedirectAttributes redireccion) {
		if (!(sesion.getAttribute(VISTA_PREVIA) instanceof CargaInicialService.VistaPrevia vista)) {
			redireccion.addFlashAttribute("mensajeError", "Primero sube el archivo y revisa la vista previa.");
			return "redirect:/carga-inicial";
		}
		try {
			CargaInicialService.ResultadoCarga resultado = cargaInicialService.confirmar(vista, usuario.getId());
			sesion.removeAttribute(VISTA_PREVIA);
			String resumen = "Carga confirmada: " + resultado.lotes()
					+ (resultado.lotes() == 1 ? " fila válida registrada como entrada." : " filas válidas registradas como entradas.");
			redireccion.addFlashAttribute("mensajeExito", resumen);
			redireccion.addFlashAttribute("cargaConfirmada", resumen);
		} catch (NegocioException error) {
			String detalle = error instanceof ValidacionException validacion
					? String.join(" ", validacion.getErrores().values())
					: error.getMessage();
			redireccion.addFlashAttribute("mensajeError", "La carga no se realizó: " + detalle + " Vuelve a subir el archivo.");
			sesion.removeAttribute(VISTA_PREVIA);
		}
		return "redirect:/carga-inicial";
	}

	@PostMapping("/descartar")
	public String descartar(HttpSession sesion) {
		sesion.removeAttribute(VISTA_PREVIA);
		return "redirect:/carga-inicial";
	}

}
