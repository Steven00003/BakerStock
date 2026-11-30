package com.bakerstock.web;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public class RecepcionDetalleForm {

	@NotNull(message = "{validacion.orden.cantidad.obligatoria}")
	@DecimalMin(value = "0", inclusive = false, message = "{validacion.orden.cantidad.positiva}")
	private BigDecimal cantidad;

	@NotNull(message = "{validacion.orden.costo.obligatorio}")
	@DecimalMin(value = "0", inclusive = true, message = "{validacion.orden.costo.negativo}")
	private BigDecimal costoUnitario;

	@NotNull(message = "{validacion.orden.recepcion.vencimiento.obligatoria}")
	@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
	private LocalDate fechaVencimiento;

	private String numeroLote;

	public BigDecimal getCantidad() {
		return cantidad;
	}

	public void setCantidad(BigDecimal cantidad) {
		this.cantidad = cantidad;
	}

	public BigDecimal getCostoUnitario() {
		return costoUnitario;
	}

	public void setCostoUnitario(BigDecimal costoUnitario) {
		this.costoUnitario = costoUnitario;
	}

	public LocalDate getFechaVencimiento() {
		return fechaVencimiento;
	}

	public void setFechaVencimiento(LocalDate fechaVencimiento) {
		this.fechaVencimiento = fechaVencimiento;
	}

	public String getNumeroLote() {
		return numeroLote;
	}

	public void setNumeroLote(String numeroLote) {
		this.numeroLote = numeroLote;
	}
}