package com.tienda.inventario.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.tienda.inventario.config.FormatoVista;
import com.tienda.inventario.config.SecurityConfig;
import com.tienda.inventario.config.TiempoConfig;
import com.tienda.inventario.dto.form.MotivoBaja;
import com.tienda.inventario.dto.vista.AlertaVencimientoDto;
import com.tienda.inventario.dto.vista.BajaReporteDto;
import com.tienda.inventario.dto.vista.ExistenciaValorizadaDto;
import com.tienda.inventario.dto.vista.IndicadorSemanaDto;
import com.tienda.inventario.dto.vista.LoteVistaDto;
import com.tienda.inventario.model.Rol;
import com.tienda.inventario.model.TipoMovimiento;
import com.tienda.inventario.model.UnidadMedida;
import com.tienda.inventario.model.Usuario;
import com.tienda.inventario.security.UsuarioAutenticado;
import com.tienda.inventario.service.CargaInicialService;
import com.tienda.inventario.service.Csv;
import com.tienda.inventario.service.ReporteService;

/**
 * Reportes y carga inicial: cada pantalla se muestra con datos para atrapar errores de plantilla; bajas, indicadores
 * y carga inicial son solo del ADMIN (RF-24 a RF-27, RF-29, RF-31).
 */
@WebMvcTest({ ReporteController.class, CargaInicialController.class })
@Import({ SecurityConfig.class, TiempoConfig.class, FormatoVista.class })
class ReportesYCargaWebTest {

	private static final LocalDate HOY = LocalDate.of(2026, 11, 9);

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ReporteService reporteService;
	@MockitoBean
	private CargaInicialService cargaInicialService;
	@MockitoBean
	private UserDetailsService userDetailsService;

	@BeforeEach
	void prepararDatos() {
		when(reporteService.existencias(any())).thenReturn(new ReporteService.ReporteExistencias(null, List.of(),
				List.of(new ExistenciaValorizadaDto(1L, "7701", "Leche entera 1 L", "Lácteos", UnidadMedida.UND,
						new BigDecimal("12"), new BigDecimal("18"), new BigDecimal("61200"))),
				new BigDecimal("61200")));
		when(reporteService.proximosAVencer(any())).thenReturn(new ReporteService.ReporteVencimientos(15,
				ReporteService.RANGOS_VENCIMIENTO, List.of(new AlertaVencimientoDto(3L, 1L, "Leche entera 1 L",
						UnidadMedida.UND, "L-0311", HOY.plusDays(1), new BigDecimal("5"), 1, LoteVistaDto.Estado.PROXIMO))));
		when(reporteService.bajas(any(), any(), any())).thenReturn(new ReporteService.ReporteBajas(
				new ReporteService.FiltroBajas(HOY.withDayOfMonth(1), HOY, null),
				List.of(new BajaReporteDto(8L, Instant.parse("2026-11-08T23:40:00Z"), TipoMovimiento.BAJA_VENCIMIENTO, 5L,
						"Queso campesino 500 g", UnidadMedida.UND, 4L, "L-1020", BigDecimal.ONE, new BigDecimal("9200"),
						"Luis Pérez")),
				List.of(new ReporteService.ResumenMotivo(MotivoBaja.VENCIMIENTO, 1, new BigDecimal("9200")),
						new ReporteService.ResumenMotivo(MotivoBaja.DANO, 0, null),
						new ReporteService.ResumenMotivo(MotivoBaja.OTRO, 0, null)),
				new BigDecimal("9200")));
		IndicadorSemanaDto semana = new IndicadorSemanaDto(LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8),
				new BigDecimal("30"), new BigDecimal("48"), new BigDecimal("4"), new BigDecimal("5.1"), 6, 100, 100);
		when(reporteService.indicadores(any(), any(), any(), any())).thenReturn(new ReporteService.ReporteIndicadores(
				LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8), List.of(semana), semana, BigDecimal.ONE,
				new BigDecimal("6.0"), new BigDecimal("7.1"), null, new BigDecimal("28.2"), null));
		when(reporteService.csvExistencias(any())).thenReturn(new Csv().fila("Código").archivo("existencias_2026-11-09.csv"));
		when(cargaInicialService.plantilla()).thenReturn(new Csv().fila("codigo").archivo("plantilla_carga_inicial.csv"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/reportes", "/reportes/existencias", "/reportes/existencias?categoria=2&pagina=3",
			"/reportes/proximos-a-vencer", "/reportes/proximos-a-vencer?dias=60" })
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_veLosReportesDeExistenciasYVencimientos(String ruta) throws Exception {
		mockMvc.perform(get(ruta)).andExpect(status().isOk());
	}

	@ParameterizedTest
	@ValueSource(strings = { "/reportes/bajas", "/reportes/bajas/csv", "/reportes/indicadores",
			"/reportes/indicadores/csv", "/carga-inicial", "/carga-inicial/plantilla" })
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noVeBajasIndicadoresNiCargaInicial(String ruta) throws Exception {
		mockMvc.perform(get(ruta)).andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void operador_noPuedeSubirLaCargaInicial() throws Exception {
		mockMvc.perform(multipart("/carga-inicial").file(archivo("7701;1;;;")).with(csrf())).andExpect(status().isForbidden());
		mockMvc.perform(post("/carga-inicial/confirmar").with(csrf())).andExpect(status().isForbidden());
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void reportes_alOperadorSoloLeMuestraSusTarjetas() throws Exception {
		mockMvc.perform(get("/reportes"))
				.andExpect(content().string(containsString("Próximos a vencer")))
				.andExpect(content().string(not(containsString("Indicadores del piloto"))))
				.andExpect(content().string(not(containsString("/carga-inicial"))));
	}

	@Test
	@WithMockUser(username = "agomez", roles = "OPERADOR")
	void existencias_muestraElValorYExportaCsv() throws Exception {
		mockMvc.perform(get("/reportes/existencias"))
				.andExpect(content().string(containsString("$ 61.200")))
				.andExpect(content().string(containsString("/reportes/existencias/csv")));
		mockMvc.perform(get("/reportes/existencias/csv"))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
				.andExpect(header().string("Content-Disposition", "attachment; filename=\"existencias_2026-11-09.csv\""));
	}

	@Test
	@WithMockUser(username = "lperez", roles = "ADMIN")
	void administrador_veBajasEIndicadores() throws Exception {
		mockMvc.perform(get("/reportes/bajas"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Queso campesino 500 g")))
				.andExpect(content().string(containsString("$ 9.200")));
		mockMvc.perform(get("/reportes/indicadores").param("basePv", "7,1").param("baseAg", "ocho"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("5,1 %")))
				.andExpect(content().string(containsString("cambio −28,2 %")))
				.andExpect(content().string(containsString("6 episodios en 1 semana")))
				.andExpect(content().string(containsString("Periodo completo")))
				.andExpect(content().string(not(containsString("Fórmula provisional"))))
				.andExpect(content().string(containsString("Escribe un número, por ejemplo 3,0.")))
				.andExpect(content().string(containsString("is-invalid")));
		verify(reporteService).indicadores(null, null, new BigDecimal("7.1"), null);
	}

	@Test
	void cargaInicial_subirMuestraLaVistaPreviaYConfirmarRegistraLasEntradas() throws Exception {
		CargaInicialService.VistaPrevia vista = new CargaInicialService.VistaPrevia("inventario.csv", List.of(
				new CargaInicialService.FilaCarga(2, "7701", "Leche entera 1 L", "12", "2026-11-28", LocalDate.of(2026, 11, 28),
						"L-0412", "3400", null),
				new CargaInicialService.FilaCarga(3, "7799", null, "5", "", null, "", "", "El código de producto no existe")));
		when(cargaInicialService.leer(eq("inventario.csv"), any())).thenReturn(vista);
		when(cargaInicialService.confirmar(eq(vista), anyLong())).thenReturn(new CargaInicialService.ResultadoCarga(1));
		MockHttpSession sesion = new MockHttpSession();

		mockMvc.perform(multipart("/carga-inicial").file(archivo("7701;12;2026-11-28;L-0412;3400")).session(sesion)
						.with(administrador()).with(csrf()))
				.andExpect(redirectedUrl("/carga-inicial"));
		mockMvc.perform(get("/carga-inicial").session(sesion).with(administrador()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("3. Vista previa")))
				.andExpect(content().string(containsString("⛔ El código de producto no existe")))
				.andExpect(content().string(containsString("Confirmar carga (1 filas)")));
		mockMvc.perform(post("/carga-inicial/confirmar").session(sesion).with(administrador()).with(csrf()))
				.andExpect(redirectedUrl("/carga-inicial"))
				.andExpect(flash().attribute("mensajeExito", "Carga confirmada: 1 fila válida registrada como entrada."))
				.andExpect(request().sessionAttributeDoesNotExist(CargaInicialController.VISTA_PREVIA));
		verify(cargaInicialService).confirmar(vista, 9L);
	}

	@Test
	void cargaInicial_sinArchivo_pideElegirlo() throws Exception {
		mockMvc.perform(post("/carga-inicial").with(administrador()).with(csrf()))
				.andExpect(redirectedUrl("/carga-inicial"))
				.andExpect(flash().attribute("mensajeError", "Elige un archivo CSV."));
		mockMvc.perform(post("/carga-inicial/confirmar").with(administrador()).with(csrf()))
				.andExpect(flash().attribute("mensajeError", "Primero sube el archivo y revisa la vista previa."));
	}

	private static MockMultipartFile archivo(String contenido) {
		return new MockMultipartFile("archivo", "inventario.csv", "text/csv", contenido.getBytes(StandardCharsets.UTF_8));
	}

	private static org.springframework.test.web.servlet.request.RequestPostProcessor administrador() {
		Usuario usuario = new Usuario();
		usuario.setId(9L);
		usuario.setUsername("lperez");
		usuario.setNombreCompleto("Luis Pérez");
		usuario.setPasswordHash("x");
		usuario.setRol(Rol.ADMIN);
		usuario.setDebeCambiarClave(false);
		return user(new UsuarioAutenticado(usuario));
	}

}
