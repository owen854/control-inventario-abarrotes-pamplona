package com.tienda.inventario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tienda.inventario.dto.form.ProveedorForm;
import com.tienda.inventario.model.Proveedor;
import com.tienda.inventario.repository.ProveedorRepository;

@ExtendWith(MockitoExtension.class)
class ProveedorServiceTest {

	@Mock
	private ProveedorRepository proveedorRepository;

	@InjectMocks
	private ProveedorService servicio;

	@Test
	void crear_guardaLosCamposOpcionalesVaciosComoNulos() {
		when(proveedorRepository.save(any(Proveedor.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

		Proveedor creado = servicio.crear(form(" Lácteos del Norte ", " ", "607 568 1020", ""));

		assertThat(creado.getNombre()).isEqualTo("Lácteos del Norte");
		assertThat(creado.getDocumento()).isNull();
		assertThat(creado.getTelefono()).isEqualTo("607 568 1020");
		assertThat(creado.getContacto()).isNull();
		assertThat(creado.isActivo()).isTrue();
	}

	@Test
	void actualizarYCambiarEstado_modificanElProveedor() {
		Proveedor proveedor = new Proveedor();
		proveedor.setId(1L);
		proveedor.setNombre("Distribuidora");
		when(proveedorRepository.findById(1L)).thenReturn(Optional.of(proveedor));

		servicio.actualizar(1L, form("Distribuidora Pamplonesa", "800.456.789-2", null, "Jorge Villamizar"));
		servicio.cambiarEstado(1L, false);

		assertThat(proveedor.getNombre()).isEqualTo("Distribuidora Pamplonesa");
		assertThat(proveedor.getDocumento()).isEqualTo("800.456.789-2");
		assertThat(proveedor.getContacto()).isEqualTo("Jorge Villamizar");
		assertThat(proveedor.isActivo()).isFalse();
	}

	private static ProveedorForm form(String nombre, String documento, String telefono, String contacto) {
		ProveedorForm form = new ProveedorForm();
		form.setNombre(nombre);
		form.setDocumento(documento);
		form.setTelefono(telefono);
		form.setContacto(contacto);
		return form;
	}

}
