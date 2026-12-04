package com.tienda.inventario;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** PostgreSQL real en Docker para las pruebas que usan la base de datos. */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresDePruebaConfig {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return new PostgreSQLContainer("postgres:16-alpine");
	}

	/** Solo el esquema: los datos de demostración del perfil dev cambiarían los conteos que verifican las pruebas. */
	@Bean
	DynamicPropertyRegistrar soloMigracionesDelEsquema() {
		return registro -> registro.add("spring.flyway.locations", () -> "classpath:db/migration");
	}

}
