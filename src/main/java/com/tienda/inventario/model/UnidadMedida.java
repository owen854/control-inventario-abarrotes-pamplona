package com.tienda.inventario.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum UnidadMedida {

	UND("und"),
	KG("kg"),
	LB("lb"),
	L("L");

	private final String abreviatura;

}
