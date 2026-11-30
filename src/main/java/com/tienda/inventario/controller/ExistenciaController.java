package com.tienda.inventario.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.tienda.inventario.service.InventarioService;

import lombok.RequiredArgsConstructor;

/** Consulta de existencias de los productos activos frente a su stock mínimo (RF-16). */
@Controller
@RequiredArgsConstructor
public class ExistenciaController {

	private final InventarioService inventarioService;

	@GetMapping("/existencias")
	public String listar(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int pagina,
			Model model) {
		model.addAttribute("existencias", inventarioService.existencias(q, null, false, pagina));
		model.addAttribute("q", q);
		return "existencias/lista";
	}

}
