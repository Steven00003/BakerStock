package com.bakerstock.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public class RecetaInsumoForm {

	@NotNull(message = "{validacion.receta.insumo.obligatorio}")
	private Long insumoId;

	@NotNull(message = "{validacion.receta.cantidad.obligatoria}")
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.receta.cantidad.positiva}")
	private BigDecimal cantidad;

	public Long getInsumoId() {
		return insumoId;
	}

	public void setInsumoId(Long insumoId) {
		this.insumoId = insumoId;
	}

	public BigDecimal getCantidad() {
		return cantidad;
	}

	public void setCantidad(BigDecimal cantidad) {
		this.cantidad = cantidad;
	}
}