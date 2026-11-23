package com.tienda.inventario.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Páginas públicas: inicio de sesión (RF-01) y aviso de privacidad (RF-05). */
@Controller
public class AuthController {

	@GetMapping("/login")
	public String login() {
		return "auth/login";
	}

	@GetMapping("/privacidad")
	public String privacidad() {
		return "privacidad";
	}

}
