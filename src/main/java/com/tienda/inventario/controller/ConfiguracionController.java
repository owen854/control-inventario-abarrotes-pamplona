package com.tienda.inventario.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.tienda.inventario.dto.form.ConfiguracionForm;
import com.tienda.inventario.exception.CampoInvalidoException;
import com.tienda.inventario.service.ConfiguracionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Umbral de días de las alertas de vencimiento (RF-21). Solo administrador. */
@Controller
@RequestMapping("/configuracion")
@RequiredArgsConstructor
public class ConfiguracionController {

	private final ConfiguracionService configuracionService;

	@GetMapping
	public String formulario(Model model) {
		ConfiguracionForm form = new ConfiguracionForm();
		form.setDiasAlertaVencimiento(String.valueOf(configuracionService.diasAlertaVencimiento()));
		model.addAttribute("form", form);
		agregarResumen(model);
		return "configuracion/formulario";
	}

	@PostMapping
	public String guardar(@Valid @ModelAttribute("form") ConfiguracionForm form, BindingResult resultado, Model model,
			RedirectAttributes redireccion) {
		if (!resultado.hasErrors()) {
			try {
				configuracionService.guardarDiasAlertaVencimiento(form.dias());
				redireccion.addFlashAttribute("mensajeExito",
						"Configuración guardada: alertas con " + form.dias() + " días de anticipación");
				return "redirect:/configuracion";
			} catch (CampoInvalidoException error) {
				resultado.rejectValue(error.getCampo(), "invalido", error.getMessage());
			}
		}
		agregarResumen(model);
		return "configuracion/formulario";
	}

	private void agregarResumen(Model model) {
		int actual = configuracionService.diasAlertaVencimiento();
		model.addAttribute("diasActuales", actual);
		model.addAttribute("lotesProximos", configuracionService.lotesProximosAVencer(actual));
	}

}
