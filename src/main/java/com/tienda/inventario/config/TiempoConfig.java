package com.tienda.inventario.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Reloj de la aplicación en la zona horaria de Colombia.
 * Todo cálculo de "hoy" debe usar este {@link Clock} (nunca {@code LocalDate.now()} sin reloj)
 * para que las pruebas puedan fijar la fecha.
 */
@Configuration
@EnableScheduling
public class TiempoConfig {

	public static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");

	@Bean
	public Clock clock() {
		return Clock.system(ZONA_COLOMBIA);
	}

}
