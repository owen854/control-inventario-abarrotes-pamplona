package com.tienda.inventario.controller;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.tienda.inventario.dto.form.MotivoBaja;
import com.tienda.inventario.service.Csv;
import com.tienda.inventario.service.ReporteService;

import lombok.RequiredArgsConstructor;

/**
 * Reportes (RF-24 a RF-27, RF-29). Existencias y próximos a vencer son para todos; bajas e indicadores solo para el
 * administrador (rutas protegidas en SecurityConfig).
 */
@Controller
@RequestMapping("/reportes")
@RequiredArgsConstructor
public class ReporteController {

	private final ReporteService reporteService;

	@GetMapping
	public String inicio() {
		return "reportes/index";
	}

	// ------------------------------------------------------------------ Existencias (RF-24)

	@GetMapping("/existencias")
	public String existencias(@RequestParam(name = "categoria", required = false) Long categoriaId,
			@RequestParam(defaultValue = "0") int pagina, Model model) {
		ReporteService.ReporteExistencias reporte = reporteService.existencias(categoriaId);
		model.addAttribute("reporte", reporte);
		model.addAttribute("filas", ReporteService.pagina(reporte.filas(), pagina));
		return "reportes/existencias";
	}

	@GetMapping("/existencias/csv")
	public ResponseEntity<byte[]> existenciasCsv(@RequestParam(name = "categoria", required = false) Long categoriaId) {
		return descargar(reporteService.csvExistencias(categoriaId));
	}

	// ------------------------------------------------------------------ Próximos a vencer (RF-25)

	@GetMapping("/proximos-a-vencer")
	public String proximosAVencer(@RequestParam(required = false) Integer dias,
			@RequestParam(defaultValue = "0") int pagina, Model model) {
		ReporteService.ReporteVencimientos reporte = reporteService.proximosAVencer(dias);
		model.addAttribute("reporte", reporte);
		model.addAttribute("lotes", ReporteService.pagina(reporte.lotes(), pagina));
		return "reportes/proximos-a-vencer";
	}

	@GetMapping("/proximos-a-vencer/csv")
	public ResponseEntity<byte[]> proximosAVencerCsv(@RequestParam(required = false) Integer dias) {
		return descargar(reporteService.csvProximosAVencer(dias));
	}

	// ------------------------------------------------------------------ Bajas (RF-26)

	@GetMapping("/bajas")
	public String bajas(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
			@RequestParam(required = false) MotivoBaja motivo, @RequestParam(defaultValue = "0") int pagina, Model model) {
		ReporteService.ReporteBajas reporte = reporteService.bajas(desde, hasta, motivo);
		model.addAttribute("reporte", reporte);
		model.addAttribute("bajas", ReporteService.pagina(reporte.bajas(), pagina));
		model.addAttribute("motivos", MotivoBaja.values());
		return "reportes/bajas";
	}

	@GetMapping("/bajas/csv")
	public ResponseEntity<byte[]> bajasCsv(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
			@RequestParam(required = false) MotivoBaja motivo) {
		return descargar(reporteService.csvBajas(desde, hasta, motivo));
	}

	// ------------------------------------------------------------------ Indicadores del piloto (RF-29)

	@GetMapping("/indicadores")
	public String indicadores(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
			@RequestParam(defaultValue = "") String basePv, @RequestParam(defaultValue = "") String baseAg, Model model) {
		BigDecimal lineaBasePv = ReporteService.leerNumero(basePv);
		BigDecimal lineaBaseAg = ReporteService.leerNumero(baseAg);
		model.addAttribute("reporte", reporteService.indicadores(desde, hasta, lineaBasePv, lineaBaseAg));
		model.addAttribute("basePv", basePv.trim());
		model.addAttribute("baseAg", baseAg.trim());
		model.addAttribute("errorBasePv", !basePv.isBlank() && lineaBasePv == null);
		model.addAttribute("errorBaseAg", !baseAg.isBlank() && lineaBaseAg == null);
		return "reportes/indicadores";
	}

	@GetMapping("/indicadores/csv")
	public ResponseEntity<byte[]> indicadoresCsv(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
			@RequestParam(defaultValue = "") String basePv, @RequestParam(defaultValue = "") String baseAg) {
		return descargar(reporteService.csvIndicadores(desde, hasta, ReporteService.leerNumero(basePv),
				ReporteService.leerNumero(baseAg)));
	}

	static ResponseEntity<byte[]> descargar(Csv.Archivo archivo) {
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(archivo.nombre()).build().toString())
				.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.body(archivo.contenido());
	}

}
