package com.tienda.inventario.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.tienda.inventario.security.CambioClaveObligatorioInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

	@Override
	public void addInterceptors(InterceptorRegistry registro) {
		registro.addInterceptor(new CambioClaveObligatorioInterceptor())
				.excludePathPatterns(CambioClaveObligatorioInterceptor.RUTA_CAMBIO_CLAVE, "/login", "/logout",
						"/privacidad", "/error", "/css/**", "/js/**", "/img/**", "/vendor/**");
	}

}
