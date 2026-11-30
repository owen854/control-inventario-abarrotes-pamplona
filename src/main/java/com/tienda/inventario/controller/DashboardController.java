package com.tienda.inventario.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Panel de inicio. Versión mínima del Sprint 1: bienvenida y menú (RF-30). */
@Controller
public class DashboardController {

	@GetMapping("/")
	public String inicio() {
		return "dashboard/index";
	}

}
