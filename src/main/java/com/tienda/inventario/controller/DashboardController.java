package com.tienda.inventario.controller;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import lombok.RequiredArgsConstructor;

/** Panel de inicio. Versión mínima del Sprint 0/1: bienvenida y menú (RF-30). */
@Controller
@RequiredArgsConstructor
public class DashboardController {

	private static final DateTimeFormatter FORMATO_FECHA =
			DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", Locale.forLanguageTag("es-CO"));

	private final Clock clock;

	@GetMapping("/")
	public String inicio(Model model) {
		model.addAttribute("hoy", LocalDate.now(clock).format(FORMATO_FECHA));
		return "dashboard/index";
	}

}
