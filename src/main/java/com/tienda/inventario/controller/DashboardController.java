package com.tienda.inventario.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.tienda.inventario.service.AlertaService;

import lombok.RequiredArgsConstructor;

/** Panel de inicio (RF-30): indicadores de alertas, accesos rápidos, lotes por vencer y últimos movimientos. */
@Controller
@RequiredArgsConstructor
public class DashboardController {

	private final AlertaService alertaService;

	@GetMapping("/")
	public String inicio(Model model) {
		model.addAttribute("panel", alertaService.panelInicio());
		return "dashboard/index";
	}

}
