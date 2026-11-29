package com.tienda.inventario.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "parametro_sistema")
@Getter
@Setter
@NoArgsConstructor
public class ParametroSistema {

	@Id
	@Column(length = 60)
	private String clave;

	@Column(nullable = false, length = 255)
	private String valor;

	@Column(length = 255)
	private String descripcion;

}
