package com.bakerstock.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public class ConteoFisicoForm {

	@NotNull(message = "{validacion.conteo.insumo.obligatorio}")
	private Long insumoId;

	@NotNull(message = "{validacion.conteo.cantidad.obligatoria}")
	@DecimalMin(value = "0", inclusive = true, message = "{validacion.conteo.cantidad.negativa}")
	private BigDecimal cantidadContada;

	private String causa;

	public Long getInsumoId() {
		return insumoId;
	}

	public void setInsumoId(Long insumoId) {
		this.insumoId = insumoId;
	}

	public BigDecimal getCantidadContada() {
		return cantidadContada;
	}

	public void setCantidadContada(BigDecimal cantidadContada) {
		this.cantidadContada = cantidadContada;
	}

	public String getCausa() {
		return causa;
	}

	public void setCausa(String causa) {
		this.causa = causa;
	}
}