package com.tienda.inventario.dto.vista;

import java.math.BigDecimal;

import com.tienda.inventario.model.TipoMovimiento;

public record TotalPorTipoDto(TipoMovimiento tipo, BigDecimal cantidad) {
}
