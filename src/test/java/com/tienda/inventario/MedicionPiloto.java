package com.tienda.inventario;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.tienda.inventario.config.TiempoConfig;

/**
 * Medición del piloto sintético con el propio sistema (EDT 5.3.1). No es una prueba de la aplicación: su nombre no
 * termina en Test, así que {@code ./mvnw verify} no la ejecuta. Se corre a mano, con Docker encendido:
 *
 * <pre>
 * python docs/documentacion-investigativa/piloto/simular_piloto.py
 * ./mvnw test -Dtest=MedicionPiloto
 * </pre>
 *
 * <ol>
 * <li>Reproduce en una base vacía, con los disparadores del sistema, cada movimiento del piloto
 * ({@code reproduccion_piloto.sql}) y comprueba que los totales coinciden con los de la simulación.</li>
 * <li>Ingresa como el propietario y descarga del sistema el CSV de indicadores PV y AG del 30/11 al 13/12/2026 con la
 * línea base, y el de bajas por vencimiento.</li>
 * <li>Cronometra en el servidor las 15 consultas de existencias del formato F-04: abrir «Existencias» y buscar el
 * producto, igual que lo haría el usuario.</li>
 * </ol>
 * El reloj de la aplicación se fija al lunes 14/12/2026 a las 00:30, cuando el piloto ya terminó.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"ADMIN_USER_INICIAL=propietario",
		"ADMIN_PASSWORD_INICIAL=clave-del-piloto"
})
@Import(PostgresDePruebaConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class MedicionPiloto {

	private static final Path CARPETA = Path.of("docs", "documentacion-investigativa", "piloto", "datos");
	private static final String DESDE = "2026-11-30";
	private static final String HASTA = "2026-12-13";
	private static final String BASE_PV = "4,8";
	private static final String BASE_AG = "3,0";
	private static final int CALENTAMIENTO = 10;
	private static final Pattern CSRF = Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"");

	@TestBean
	private Clock clock;

	static Clock clock() {
		return Clock.fixed(Instant.parse("2026-12-14T05:30:00Z"), TiempoConfig.ZONA_COLOMBIA);
	}

	@LocalServerPort
	private int puerto;
	@Autowired
	private JdbcTemplate jdbc;
	@Autowired
	private TransactionTemplate transaccion;

	private final HttpClient cliente = HttpClient.newBuilder()
			.cookieHandler(new CookieManager())
			.followRedirects(HttpClient.Redirect.NEVER)
			.build();

	@Test
	void medirElPiloto() throws Exception {
		reproducir();
		comprobarTotales();
		ingresar();
		descargar("/reportes/indicadores/csv?desde=" + DESDE + "&hasta=" + HASTA + "&basePv=" + BASE_PV + "&baseAg="
				+ BASE_AG, "sistema_indicadores.csv");
		descargar("/reportes/bajas/csv?desde=" + DESDE + "&hasta=" + HASTA + "&motivo=VENCIMIENTO",
				"sistema_bajas_por_vencimiento.csv");
		exportarEventos();
		cronometrarConsultas();
	}

	/** Una sola transacción: now() no cambia y el script reemplaza esa marca por la fecha y hora simulada. */
	private void reproducir() throws IOException {
		List<String> sentencias = Files.readAllLines(CARPETA.resolve("reproduccion_piloto.sql")).stream()
				.filter(linea -> !linea.isBlank() && !linea.startsWith("--"))
				.toList();
		long inicio = System.nanoTime();
		transaccion.executeWithoutResult(estado -> sentencias.forEach(jdbc::execute));
		System.out.printf("Reproducción: %d sentencias en %.1f s%n", sentencias.size(),
				(System.nanoTime() - inicio) / 1e9);
	}

	private void comprobarTotales() throws IOException {
		Map<String, BigDecimal> esperado = new LinkedHashMap<>();
		List<String> control = leer(CARPETA.resolve("control_reproduccion.csv"));
		for (String linea : control.subList(1, control.size())) {
			String[] campos = linea.split(";");
			esperado.put(campos[0], new BigDecimal(campos[1]));
		}
		Map<String, BigDecimal> obtenido = new LinkedHashMap<>();
		jdbc.query("select tipo, sum(cantidad) from movimiento group by tipo",
				(fila) -> {
					obtenido.put("movimientos_" + fila.getString(1), fila.getBigDecimal(2));
				});
		obtenido.put("eventos_de_agotamiento",
				jdbc.queryForObject("select count(*) from evento_agotamiento", BigDecimal.class));
		obtenido.put("eventos_abiertos_al_final",
				jdbc.queryForObject("select count(*) from evento_agotamiento where fin is null", BigDecimal.class));
		obtenido.put("solicitudes_registradas", jdbc.queryForObject(
				"select coalesce(sum(solicitudes_no_atendidas), 0) from evento_agotamiento", BigDecimal.class));
		jdbc.query("select p.codigo, coalesce(sum(l.cantidad_actual), 0) from producto p left join lote l"
				+ " on l.producto_id = p.id group by p.codigo", (fila) -> {
					obtenido.put("existencia_final_" + fila.getString(1), fila.getBigDecimal(2));
				});
		esperado.forEach((clave, valor) -> {
			if (obtenido.containsKey(clave)) {
				assertThat(obtenido.get(clave)).as(clave).isEqualByComparingTo(valor);
			}
		});
		Integer invertidos = jdbc.queryForObject("select count(*) from evento_agotamiento where fin < inicio",
				Integer.class);
		assertThat(invertidos).as("agotamientos con fin antes del inicio").isZero();
		System.out.println("Totales de la reproducción iguales a los de la simulación: " + obtenido.size()
				+ " controles");
	}

	private void ingresar() throws Exception {
		HttpResponse<String> formulario = cliente.send(get("/login"), HttpResponse.BodyHandlers.ofString());
		Matcher csrf = CSRF.matcher(formulario.body());
		assertThat(csrf.find()).as("token CSRF del formulario de ingreso").isTrue();
		String cuerpo = "username=propietario&password=" + URLEncoder.encode("clave-del-piloto", StandardCharsets.UTF_8)
				+ "&_csrf=" + URLEncoder.encode(csrf.group(1), StandardCharsets.UTF_8);
		HttpResponse<String> respuesta = cliente.send(HttpRequest.newBuilder(url("/login"))
				.header("Content-Type", "application/x-www-form-urlencoded")
				.POST(HttpRequest.BodyPublishers.ofString(cuerpo)).build(), HttpResponse.BodyHandlers.ofString());
		assertThat(respuesta.statusCode()).isEqualTo(302);
		assertThat(respuesta.headers().firstValue("Location").orElse("")).doesNotContain("error");
	}

	private void descargar(String ruta, String archivo) throws Exception {
		HttpResponse<byte[]> respuesta = cliente.send(get(ruta), HttpResponse.BodyHandlers.ofByteArray());
		assertThat(respuesta.statusCode()).as(ruta).isEqualTo(200);
		Files.write(CARPETA.resolve(archivo), respuesta.body());
		System.out.println("Descargado del sistema: " + archivo);
	}

	private void exportarEventos() throws IOException {
		List<String> filas = new ArrayList<>();
		filas.add("codigo;producto;alta_rotacion;inicio;fin;solicitudes_no_atendidas");
		jdbc.query("""
				select p.codigo, p.nombre, p.alta_rotacion,
				       to_char(e.inicio at time zone 'America/Bogota', 'DD/MM/YYYY HH24:MI'),
				       coalesce(to_char(e.fin at time zone 'America/Bogota', 'DD/MM/YYYY HH24:MI'), ''),
				       e.solicitudes_no_atendidas
				  from evento_agotamiento e join producto p on p.id = e.producto_id
				 order by e.inicio, p.codigo""", (fila) -> {
			filas.add(String.join(";", fila.getString(1), fila.getString(2), fila.getBoolean(3) ? "sí" : "no",
					fila.getString(4), fila.getString(5), String.valueOf(fila.getInt(6))));
		});
		escribir("sistema_eventos_de_agotamiento.csv", filas);
	}

	/**
	 * Tiempo del servidor en cada consulta: la página «Existencias» (el usuario la abre desde el menú) y la búsqueda del
	 * producto (una o dos veces, según el F-04). Antes se hacen unas consultas sin medir, como en un servidor que ya
	 * estaba atendiendo.
	 */
	private void cronometrarConsultas() throws Exception {
		List<String> consultas = leer(CARPETA.resolve("consultas_a_cronometrar.csv"));
		for (int i = 0; i < CALENTAMIENTO; i++) {
			cargar("/existencias");
			cargar("/existencias?q=leche");
		}
		List<String> filas = new ArrayList<>();
		filas.add("n;tarea;texto_buscado;busquedas;existencias_ms;busqueda_ms;servidor_ms");
		for (String consulta : consultas.subList(1, consultas.size())) {
			String[] c = consulta.split(";");
			int busquedas = Integer.parseInt(c[3]);
			double pagina = cargar("/existencias");
			double busqueda = 0;
			for (int b = 0; b < busquedas; b++) {
				busqueda += cargar("/existencias?q=" + URLEncoder.encode(c[2], StandardCharsets.UTF_8));
			}
			filas.add(String.join(";", c[0], c[1], c[2], c[3], ms(pagina), ms(busqueda), ms(pagina + busqueda)));
		}
		escribir("sistema_tiempo_de_respuesta.csv", filas);
	}

	/** Milisegundos desde que se pide la página hasta recibirla completa. */
	private double cargar(String ruta) throws Exception {
		long inicio = System.nanoTime();
		HttpResponse<String> respuesta = cliente.send(get(ruta), HttpResponse.BodyHandlers.ofString());
		double milisegundos = (System.nanoTime() - inicio) / 1e6;
		assertThat(respuesta.statusCode()).as(ruta).isEqualTo(200);
		return milisegundos;
	}

	private HttpRequest get(String ruta) {
		return HttpRequest.newBuilder(url(ruta)).GET().build();
	}

	private URI url(String ruta) {
		return URI.create("http://localhost:" + puerto + ruta);
	}

	private static String ms(double valor) {
		return String.format(Locale.ROOT, "%.1f", valor).replace('.', ',');
	}

	private static List<String> leer(Path archivo) throws IOException {
		List<String> lineas = new ArrayList<>(Files.readAllLines(archivo, StandardCharsets.UTF_8));
		lineas.set(0, lineas.get(0).replace("\uFEFF", ""));
		return lineas;
	}

	private static void escribir(String archivo, List<String> filas) throws IOException {
		Files.writeString(CARPETA.resolve(archivo), "\uFEFF" + String.join("\n", filas) + "\n", StandardCharsets.UTF_8);
		System.out.println("Escrito: " + archivo);
	}

}
