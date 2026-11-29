package com.tienda.inventario;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Testcontainers;

// Arranca la aplicación completa: Flyway aplica V1..V3 y Hibernate valida las entidades contra el esquema.
@SpringBootTest(properties = {
		"ADMIN_USER_INICIAL=admin-prueba",
		"ADMIN_PASSWORD_INICIAL=clave-de-prueba"
})
@Import(PostgresDePruebaConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class InventarioApplicationTests {

	@Test
	void contextLoads() {
	}

}
