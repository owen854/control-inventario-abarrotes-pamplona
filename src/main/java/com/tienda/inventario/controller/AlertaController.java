package com.tienda.inventario.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.tienda.inventario.service.AlertaService;

import lombok.RequiredArgsConstructor;

/** Alertas de stock (RF-19) y de vencimiento (RF-20). */
@Controller
@RequiredArgsConstructor
public class AlertaController {

	private final AlertaService alertaService;

	@GetMapping("/alertas")
	public String alertas(@RequestParam(defaultValue = "stock") String tab, @RequestParam(defaultValue = "") String f,
			Model model) {
		model.addAttribute("alertas", alertaService.vistaAlertas(tab, f));
		return "alertas/lista";
	}

}
