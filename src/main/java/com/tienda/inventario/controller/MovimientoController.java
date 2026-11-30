package com.tienda.inventario.controller;

import java.time.LocalDate;
import java.util.stream.Collectors;

import org.springframework.format.annotation.DateTimeFormat;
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
import com.tienda.inventario.dto.form.AjusteForm;
import com.tienda.inventario.dto.form.BajaForm;
import com.tienda.inventario.dto.form.EntradaForm;
import com.tienda.inventario.dto.form.MotivoBaja;
import com.tienda.inventario.dto.form.VentaForm;
import com.tienda.inventario.exception.ExistenciaInsuficienteException;
import com.tienda.inventario.exception.NegocioException;
import com.tienda.inventario.exception.ValidacionException;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.security.UsuarioAutenticado;
import com.tienda.inventario.service.MovimientoService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Entradas (RF-12), ventas FEFO (RF-13), bajas (RF-14), ajustes (RF-18) e historial de movimientos (RF-17). */
@Controller
@RequestMapping("/movimientos")
@RequiredArgsConstructor
public class MovimientoController {

	private final MovimientoService movimientoService;
	private final FormatoVista formato;

	// ------------------------------------------------------------------ Historial (RF-17)

	@GetMapping
	public String historial(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
			@RequestParam(name = "producto", required = false) Long productoId,
			@RequestParam(required = false) TipoMovimiento tipo,
			@RequestParam(name = "usuario", required = false) Long usuarioId,
			@RequestParam(defaultValue = "0") int pagina, Model model) {
		MovimientoService.FiltroMovimientos filtro = new MovimientoService.FiltroMovimientos(desde, hasta, productoId,
				tipo, usuarioId);
		model.addAttribute("movimientos", movimientoService.historial(filtro, pagina));
		model.addAttribute("filtro", filtro);
		model.addAttribute("opciones", movimientoService.opcionesHistorial());
		return "movimientos/lista";
	}

	// ------------------------------------------------------------------ Entradas (RF-10, RF-12)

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

	// ------------------------------------------------------------------ Ventas (RF-13)

	@GetMapping("/venta")
	public String venta(@RequestParam(defaultValue = "") String q,
			@RequestParam(name = "producto", required = false) Long productoId,
			@RequestParam(required = false) String cantidad, Model model) {
		model.addAttribute("venta", movimientoService.prepararVenta(q, productoId, cantidad));
		return "movimientos/venta";
	}

	@PostMapping("/venta")
	public String registrarVenta(@Valid @ModelAttribute("form") VentaForm form, BindingResult resultado,
			@AuthenticationPrincipal UsuarioAutenticado usuario, RedirectAttributes redireccion) {
		if (resultado.hasErrors()) {
			redireccion.addFlashAttribute("mensajeError", resultado.getAllErrors().get(0).getDefaultMessage());
			return volverALaVenta(form, redireccion);
		}
		try {
			MovimientoService.VentaRegistrada venta = movimientoService.registrarVenta(form, usuario.getId());
			String resumen = "Venta registrada: " + formato.cantidad(venta.cantidad(), venta.unidad()) + " de "
					+ venta.producto() + ".";
			String lotes = venta.asignaciones().stream()
					.map(a -> formato.codigoLote(a.codigoLote(), a.loteId()) + ": " + formato.cantidad(a.cantidad(), venta.unidad()))
					.collect(Collectors.joining(" · "));
			redireccion.addFlashAttribute("mensajeExito", resumen);
			redireccion.addFlashAttribute("ventaRegistrada",
					resumen + " " + lotes + (venta.agotado() ? " El producto quedó agotado." : ""));
			return "redirect:/movimientos/venta";
		} catch (ExistenciaInsuficienteException error) {
			redireccion.addFlashAttribute("mensajeError", "No hay existencia suficiente.");
			return volverALaVenta(form, redireccion);
		} catch (NegocioException error) {
			redireccion.addFlashAttribute("mensajeError", error.getMessage());
			return volverALaVenta(form, redireccion);
		}
	}

	private static String volverALaVenta(VentaForm form, RedirectAttributes redireccion) {
		if (form.getProductoId() != null) {
			redireccion.addAttribute("producto", form.getProductoId());
			redireccion.addAttribute("cantidad", form.getCantidad());
		}
		return "redirect:/movimientos/venta";
	}

	// ------------------------------------------------------------------ Bajas (RF-14)

	@GetMapping("/baja")
	public String baja(@RequestParam(name = "producto", required = false) Long productoId,
			@RequestParam(name = "lote", required = false) Long loteId, Model model) {
		MovimientoService.VistaBaja vista = movimientoService.prepararBaja(productoId, loteId);
		model.addAttribute("form", vista.form());
		model.addAttribute("prellenado", vista.prellenadoDesdeAlerta());
		agregarOpcionesBaja(model, vista.opciones());
		return "movimientos/baja";
	}

	@PostMapping("/baja")
	public String registrarBaja(@Valid @ModelAttribute("form") BajaForm form, BindingResult resultado,
			@AuthenticationPrincipal UsuarioAutenticado usuario, Model model, RedirectAttributes redireccion) {
		movimientoService.validarBaja(form).forEach((campo, mensaje) -> rechazar(resultado, campo, mensaje));
		if (!resultado.hasErrors()) {
			try {
				MovimientoService.BajaRegistrada baja = movimientoService.registrarBaja(form, usuario.getId());
				String resumen = "Baja registrada: " + formato.cantidad(baja.cantidad(), baja.unidad()) + " de "
						+ baja.producto() + " (lote " + formato.codigoLote(baja.codigoLote(), baja.loteId()) + ").";
				redireccion.addFlashAttribute("mensajeExito", resumen);
				redireccion.addFlashAttribute("bajaRegistrada", resumen);
				return "redirect:/movimientos/baja";
			} catch (ValidacionException error) {
				error.getErrores().forEach((campo, mensaje) -> rechazar(resultado, campo, mensaje));
			} catch (NegocioException error) {
				resultado.reject("negocio", error.getMessage());
			}
		}
		model.addAttribute("prellenado", false);
		agregarOpcionesBaja(model, movimientoService.opcionesBaja(form.getProductoId()));
		return "movimientos/baja";
	}

	// ------------------------------------------------------------------ Ajustes (RF-18, solo administrador)

	@GetMapping("/ajustes")
	public String ajuste(@RequestParam(name = "producto", required = false) Long productoId,
			@RequestParam(name = "lote", required = false) Long loteId,
			@RequestParam(name = "movimiento", required = false) Long movimientoId, Model model) {
		MovimientoService.VistaAjuste vista = movimientoService.prepararAjuste(productoId, loteId, movimientoId);
		model.addAttribute("form", vista.form());
		model.addAttribute("origen", vista.origen());
		model.addAttribute("opciones", vista.opciones());
		return "movimientos/ajuste";
	}

	@PostMapping("/ajustes")
	public String registrarAjuste(@Valid @ModelAttribute("form") AjusteForm form, BindingResult resultado,
			@AuthenticationPrincipal UsuarioAutenticado usuario, Model model, RedirectAttributes redireccion) {
		movimientoService.validarAjuste(form).forEach((campo, mensaje) -> rechazar(resultado, campo, mensaje));
		if (!resultado.hasErrors()) {
			try {
				MovimientoService.AjusteRegistrado ajuste = movimientoService.registrarAjuste(form, usuario.getId());
				String signo = ajuste.tipo() == TipoMovimiento.AJUSTE_POSITIVO ? "+" : "−";
				String resumen = "Ajuste registrado: " + signo + formato.cantidad(ajuste.cantidad(), ajuste.unidad())
						+ " en " + ajuste.producto() + " (lote " + formato.codigoLote(ajuste.codigoLote(), ajuste.loteId())
						+ "). El lote queda con " + formato.cantidad(ajuste.existenciaLote(), ajuste.unidad()) + ".";
				redireccion.addFlashAttribute("mensajeExito", resumen);
				redireccion.addFlashAttribute("ajusteRegistrado", resumen);
				return "redirect:/movimientos/ajustes";
			} catch (ValidacionException error) {
				error.getErrores().forEach((campo, mensaje) -> rechazar(resultado, campo, mensaje));
			} catch (NegocioException error) {
				resultado.reject("negocio", error.getMessage());
			}
		}
		model.addAttribute("origen", movimientoService.origenAjuste(form.getMovimientoOrigenId()));
		model.addAttribute("opciones", movimientoService.opcionesAjuste(form.getProductoId()));
		return "movimientos/ajuste";
	}

	private static void agregarOpcionesBaja(Model model, MovimientoService.OpcionesBaja opciones) {
		model.addAttribute("opciones", opciones);
		model.addAttribute("motivos", MotivoBaja.values());
	}

	private static void rechazar(BindingResult resultado, String campo, String mensaje) {
		if (!resultado.hasFieldErrors(campo)) {
			resultado.rejectValue(campo, "invalido", mensaje);
		}
	}

}
