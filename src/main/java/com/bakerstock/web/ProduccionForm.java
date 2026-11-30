package com.bakerstock.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public class ProduccionForm {

	@NotNull(message = "{validacion.produccion.receta.obligatoria}")
	private Long recetaId;

	@NotNull(message = "{validacion.produccion.cantidad.obligatoria}")
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.produccion.cantidad.positiva}")
	private BigDecimal cantidadObtenida;

	public Long getRecetaId() {
		return recetaId;
	}

	public void setRecetaId(Long recetaId) {
		this.recetaId = recetaId;
	}

	public BigDecimal getCantidadObtenida() {
		return cantidadObtenida;
	}

	public void setCantidadObtenida(BigDecimal cantidadObtenida) {
		this.cantidadObtenida = cantidadObtenida;
	}
}